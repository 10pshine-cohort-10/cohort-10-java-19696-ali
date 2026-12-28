package com.contactmanager.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.contactmanager.entity.Contact;
import com.contactmanager.entity.ContactEmail;
import com.contactmanager.entity.EmailLabel;
import com.contactmanager.repository.ContactRepository;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/** Contact management through the real security chain, controllers, services and JPA. */
class ContactFlowTest extends AbstractContactIntegrationTest {

    @Autowired
    private ContactRepository contactRepository;
    @Autowired
    private PlatformTransactionManager transactionManager;
    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    void contactEndpointsRequireAuthentication() throws Exception {
        mockMvc.perform(get("/api/contacts")).andExpect(status().isUnauthorized());
        mockMvc.perform(post("/api/contacts").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void contactLifecycle() throws Exception {
        String token = register(uniqueEmail());
        long id = createContact(token, "Ann", "Lee", "ann@acme.com");

        mockMvc.perform(get("/api/contacts").header(HttpHeaders.AUTHORIZATION, bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].firstName").value("Ann"))
                .andExpect(jsonPath("$.content[0].emails[0].label").value("WORK"))
                .andExpect(jsonPath("$.content[0].phones[0].number").value("+923001234567"));

        mockMvc.perform(get("/api/contacts/" + id).header(HttpHeaders.AUTHORIZATION, bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Engineer"));

        String update = "{\"firstName\":\"Anna\",\"lastName\":\"Leigh\",\"title\":\"Architect\","
                + "\"emails\":[{\"label\":\"PERSONAL\",\"address\":\"Anna@Mail.com\"}],\"phones\":[]}";
        mockMvc.perform(put("/api/contacts/" + id)
                        .header(HttpHeaders.AUTHORIZATION, bearer(token))
                        .contentType(MediaType.APPLICATION_JSON).content(update))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.firstName").value("Anna"))
                .andExpect(jsonPath("$.emails", hasSize(1)))
                .andExpect(jsonPath("$.emails[0].address").value("anna@mail.com"))
                .andExpect(jsonPath("$.phones", hasSize(0)));

        mockMvc.perform(get("/api/contacts/" + id).header(HttpHeaders.AUTHORIZATION, bearer(token)))
                .andExpect(jsonPath("$.lastName").value("Leigh"))
                .andExpect(jsonPath("$.phones", hasSize(0)));

        mockMvc.perform(delete("/api/contacts/" + id).header(HttpHeaders.AUTHORIZATION, bearer(token)))
                .andExpect(status().isNoContent());
        mockMvc.perform(get("/api/contacts/" + id).header(HttpHeaders.AUTHORIZATION, bearer(token)))
                .andExpect(status().isNotFound());
    }

    @Test
    void invalidContactsAreRejectedWithFieldErrors() throws Exception {
        String token = register(uniqueEmail());
        String body = "{\"firstName\":\"\",\"lastName\":\"Lee\",\"emails\":[{\"label\":\"WORK\",\"address\":\"bad\"}]}";

        mockMvc.perform(post("/api/contacts")
                        .header(HttpHeaders.AUTHORIZATION, bearer(token))
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.firstName").exists())
                .andExpect(jsonPath("$.fieldErrors['emails[0].address']").exists());
    }

    @Test
    void listIsPaginatedAndSearchableByFirstOrLastName() throws Exception {
        String token = register(uniqueEmail());
        for (int i = 0; i < 12; i++) {
            createContact(token, "Person" + i, String.format("Surname%02d", i), "p" + i + "@example.com");
        }
        createContact(token, "Zed", "Unique", "zed@example.com");

        mockMvc.perform(get("/api/contacts").param("size", "5").param("page", "1")
                        .header(HttpHeaders.AUTHORIZATION, bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(5)))
                .andExpect(jsonPath("$.page").value(1))
                .andExpect(jsonPath("$.totalElements").value(13))
                .andExpect(jsonPath("$.totalPages").value(3))
                .andExpect(jsonPath("$.content[0].lastName").value("Surname05"));

        mockMvc.perform(get("/api/contacts").param("search", "uNiQuE")
                        .header(HttpHeaders.AUTHORIZATION, bearer(token)))
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].firstName").value("Zed"));

        mockMvc.perform(get("/api/contacts").param("search", "person1")
                        .header(HttpHeaders.AUTHORIZATION, bearer(token)))
                .andExpect(jsonPath("$.totalElements").value(3));
    }

    @Test
    void simultaneousUpdatesOfOneContactAllSucceed() throws Exception {
        String token = register(uniqueEmail());
        long id = createContact(token, "Ann", "Lee", "ann@acme.com");
        int updates = 6;
        ExecutorService pool = Executors.newFixedThreadPool(updates);
        try {
            List<Callable<Integer>> tasks = new ArrayList<>();
            for (int i = 0; i < updates; i++) {
                String body = "{\"firstName\":\"Ann\",\"lastName\":\"Lee\","
                        + "\"emails\":[{\"label\":\"WORK\",\"address\":\"ann" + i + "@acme.com\"}]}";
                tasks.add(() -> mockMvc.perform(put("/api/contacts/" + id)
                                .header(HttpHeaders.AUTHORIZATION, bearer(token))
                                .contentType(MediaType.APPLICATION_JSON).content(body))
                        .andReturn().getResponse().getStatus());
            }
            for (Future<Integer> result : pool.invokeAll(tasks)) {
                assertThat(result.get()).isEqualTo(200);
            }
        } finally {
            pool.shutdownNow();
        }

        mockMvc.perform(get("/api/contacts/" + id).header(HttpHeaders.AUTHORIZATION, bearer(token)))
                .andExpect(jsonPath("$.emails", hasSize(1)))
                .andExpect(jsonPath("$.phones", hasSize(0)));
    }

    /** Without the lock the second update would read the old emails, then fail when it tries to delete them. */
    @Test
    void anUpdateWaitsUntilAnotherTransactionReleasesTheContact() throws Exception {
        String token = register(uniqueEmail());
        long id = createContact(token, "Ann", "Lee", "ann@acme.com");
        String body = "{\"firstName\":\"Second\",\"lastName\":\"Lee\","
                + "\"emails\":[{\"label\":\"WORK\",\"address\":\"second@acme.com\"}]}";
        ExecutorService pool = Executors.newSingleThreadExecutor();
        try {
            Future<Integer> second = new TransactionTemplate(transactionManager).execute(status -> {
                Long ownerId = contactRepository.findById(id).orElseThrow().getOwner().getId();
                Contact contact = contactRepository.findByIdAndOwnerIdForUpdate(id, ownerId).orElseThrow();
                contact.clearEmails();
                contact.addEmail(new ContactEmail(EmailLabel.WORK, "first@acme.com"));
                contactRepository.saveAndFlush(contact);

                Future<Integer> update = pool.submit(() -> mockMvc.perform(put("/api/contacts/" + id)
                                .header(HttpHeaders.AUTHORIZATION, bearer(token))
                                .contentType(MediaType.APPLICATION_JSON).content(body))
                        .andReturn().getResponse().getStatus());
                // Same thread, so that session_id() is the session of this transaction
                await().pollInSameThread().atMost(Duration.ofSeconds(10)).until(() -> jdbcTemplate.queryForObject("""
                        select count(*) from information_schema.sessions
                        where blocker_id = session_id() and lower(executing_statement) like 'select%for update%'
                        """, Integer.class) == 1);
                return update;
            });

            assertThat(second.get(10, TimeUnit.SECONDS)).isEqualTo(200);
        } finally {
            pool.shutdownNow();
        }

        mockMvc.perform(get("/api/contacts/" + id).header(HttpHeaders.AUTHORIZATION, bearer(token)))
                .andExpect(jsonPath("$.firstName").value("Second"))
                .andExpect(jsonPath("$.emails", hasSize(1)))
                .andExpect(jsonPath("$.emails[0].address").value("second@acme.com"));
    }

    @Test
    void aPageBeyondTheEndIsEmpty() throws Exception {
        String token = register(uniqueEmail());
        createContact(token, "Ann", "Lee", "ann@acme.com");

        mockMvc.perform(get("/api/contacts").param("page", String.valueOf(Integer.MAX_VALUE))
                        .header(HttpHeaders.AUTHORIZATION, bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(0)))
                .andExpect(jsonPath("$.totalElements").value(1));
    }

    @Test
    void contactsAreIsolatedBetweenUsers() throws Exception {
        String alice = register(uniqueEmail());
        String bob = register(uniqueEmail());
        long id = createContact(alice, "Ann", "Lee", "ann@acme.com");
        String update = "{\"firstName\":\"Hacked\",\"lastName\":\"Lee\"}";

        mockMvc.perform(get("/api/contacts/" + id).header(HttpHeaders.AUTHORIZATION, bearer(bob)))
                .andExpect(status().isNotFound());
        mockMvc.perform(put("/api/contacts/" + id)
                        .header(HttpHeaders.AUTHORIZATION, bearer(bob))
                        .contentType(MediaType.APPLICATION_JSON).content(update))
                .andExpect(status().isNotFound());
        mockMvc.perform(delete("/api/contacts/" + id).header(HttpHeaders.AUTHORIZATION, bearer(bob)))
                .andExpect(status().isNotFound());
        mockMvc.perform(get("/api/contacts").header(HttpHeaders.AUTHORIZATION, bearer(bob)))
                .andExpect(jsonPath("$.totalElements").value(0));

        mockMvc.perform(get("/api/contacts/" + id).header(HttpHeaders.AUTHORIZATION, bearer(alice)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.firstName").value("Ann"));
    }
}
