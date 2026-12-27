package com.contactmanager.controller;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.contactmanager.dto.ContactRequest;
import com.contactmanager.dto.ContactResponse;
import com.contactmanager.dto.EmailDto;
import com.contactmanager.dto.PageResponse;
import com.contactmanager.dto.PhoneDto;
import com.contactmanager.entity.EmailLabel;
import com.contactmanager.entity.PhoneLabel;
import com.contactmanager.exception.GlobalExceptionHandler;
import com.contactmanager.exception.ResourceNotFoundException;
import com.contactmanager.security.UserPrincipal;
import com.contactmanager.service.ContactService;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.method.annotation.AuthenticationPrincipalArgumentResolver;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

@ExtendWith(MockitoExtension.class)
class ContactControllerTest {

    private static final Long USER_ID = 7L;

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Mock
    private ContactService contactService;
    @InjectMocks
    private ContactController controller;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(controller)
                .setControllerAdvice(new GlobalExceptionHandler())
                .setCustomArgumentResolvers(new AuthenticationPrincipalArgumentResolver())
                .build();
        UserPrincipal principal = new UserPrincipal(USER_ID, "ali@example.com", "hash", "security-key");
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(principal, null, principal.getAuthorities()));
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    private static ContactResponse sampleContact() {
        return new ContactResponse(5L, "Ann", "Lee", "Engineer",
                List.of(new EmailDto(EmailLabel.WORK, "ann@acme.com")),
                List.of(new PhoneDto(PhoneLabel.MOBILE, "+923001234567")), null, null);
    }

    private String json(Object value) throws Exception {
        return objectMapper.writeValueAsString(value);
    }

    @Test
    void listPassesSearchAndPagingToTheService() throws Exception {
        when(contactService.search(USER_ID, "ann", 2, 5, "firstName", "desc"))
                .thenReturn(new PageResponse<>(List.of(sampleContact()), 2, 5, 11, 3));

        mockMvc.perform(get("/api/contacts")
                        .param("search", "ann").param("page", "2").param("size", "5")
                        .param("sortBy", "firstName").param("direction", "desc"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].firstName").value("Ann"))
                .andExpect(jsonPath("$.content[0].emails[0].address").value("ann@acme.com"))
                .andExpect(jsonPath("$.page").value(2))
                .andExpect(jsonPath("$.totalElements").value(11))
                .andExpect(jsonPath("$.totalPages").value(3));
    }

    @Test
    void listUsesDefaults() throws Exception {
        when(contactService.search(USER_ID, null, 0, 10, "lastName", "asc"))
                .thenReturn(new PageResponse<>(List.of(), 0, 10, 0, 0));

        mockMvc.perform(get("/api/contacts"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content").isEmpty());
    }

    @Test
    void listRejectsAnOverlongSearchTerm() throws Exception {
        mockMvc.perform(get("/api/contacts").param("search", "a".repeat(202)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
        verifyNoInteractions(contactService);
    }

    @Test
    void getReturnsOneContact() throws Exception {
        when(contactService.get(USER_ID, 5L)).thenReturn(sampleContact());

        mockMvc.perform(get("/api/contacts/5"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(5))
                .andExpect(jsonPath("$.phones[0].label").value("MOBILE"));
    }

    @Test
    void getUnknownContactReturns404() throws Exception {
        when(contactService.get(USER_ID, 99L)).thenThrow(new ResourceNotFoundException("Contact 99 was not found"));

        mockMvc.perform(get("/api/contacts/99"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Contact 99 was not found"))
                .andExpect(jsonPath("$.path").value("/api/contacts/99"));
    }

    @Test
    void nonNumericIdReturns400() throws Exception {
        mockMvc.perform(get("/api/contacts/abc"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400));
        verifyNoInteractions(contactService);
    }

    @Test
    void createReturns201() throws Exception {
        ContactRequest request = new ContactRequest("Ann", "Lee", "Engineer",
                List.of(new EmailDto(EmailLabel.WORK, "ann@acme.com")),
                List.of(new PhoneDto(PhoneLabel.MOBILE, "+923001234567")));
        when(contactService.create(eq(USER_ID), any(ContactRequest.class))).thenReturn(sampleContact());

        mockMvc.perform(post("/api/contacts").contentType(MediaType.APPLICATION_JSON).content(json(request)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(5));
    }

    @Test
    void createValidatesNamesAndNestedEmailsAndPhones() throws Exception {
        ContactRequest invalid = new ContactRequest(" ", "", null,
                List.of(new EmailDto(EmailLabel.WORK, "nope")),
                List.of(new PhoneDto(PhoneLabel.HOME, "12")));

        mockMvc.perform(post("/api/contacts").contentType(MediaType.APPLICATION_JSON).content(json(invalid)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.firstName").exists())
                .andExpect(jsonPath("$.fieldErrors.lastName").exists())
                .andExpect(jsonPath("$.fieldErrors['emails[0].address']").exists())
                .andExpect(jsonPath("$.fieldErrors['phones[0].number']").exists());
        verifyNoInteractions(contactService);
    }

    @Test
    void createRejectsNullRowsAndPhonesWithoutDigits() throws Exception {
        String body = "{\"firstName\":\"Ann\",\"lastName\":\"Lee\",\"emails\":[null],"
                + "\"phones\":[null,{\"label\":\"WORK\",\"number\":\"--- ---\"}]}";

        mockMvc.perform(post("/api/contacts").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors['emails[0]']").value("Email entry must not be null"))
                .andExpect(jsonPath("$.fieldErrors['phones[0]']").value("Phone entry must not be null"))
                .andExpect(jsonPath("$.fieldErrors['phones[1].number']").value("Phone number is not valid"));
        verifyNoInteractions(contactService);
    }

    @Test
    void createRejectsPhonesLongerThanTheColumn() throws Exception {
        ContactRequest request = new ContactRequest("Ann", "Lee", null, null,
                List.of(new PhoneDto(PhoneLabel.WORK, "+" + "1".repeat(25))));

        mockMvc.perform(post("/api/contacts").contentType(MediaType.APPLICATION_JSON).content(json(request)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors['phones[0].number']")
                        .value("Phone number must be at most 25 characters"));
        verifyNoInteractions(contactService);
    }

    @Test
    void createRejectsEmailAddressesTheDatabaseCannotStore() throws Exception {
        ContactRequest request = new ContactRequest("Ann", "Lee", null,
                List.of(new EmailDto(EmailLabel.WORK, "\u0639\u0644\u06cc@example.com")), null);

        mockMvc.perform(post("/api/contacts").contentType(MediaType.APPLICATION_JSON).content(json(request)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors['emails[0].address']").value("Email address is not valid"));
    }

    @Test
    void createRejectsUnknownLabels() throws Exception {
        String body = "{\"firstName\":\"Ann\",\"lastName\":\"Lee\",\"emails\":[{\"label\":\"BOSS\",\"address\":\"a@b.com\"}]}";

        mockMvc.perform(post("/api/contacts").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("The request body is missing or malformed"));
    }

    @Test
    void updateReturnsTheUpdatedContact() throws Exception {
        ContactRequest request = new ContactRequest("Anna", "Lee", null, List.of(), List.of());
        when(contactService.update(eq(USER_ID), eq(5L), any(ContactRequest.class))).thenReturn(sampleContact());

        mockMvc.perform(put("/api/contacts/5").contentType(MediaType.APPLICATION_JSON).content(json(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.lastName").value("Lee"));
    }

    @Test
    void deleteReturns204() throws Exception {
        mockMvc.perform(delete("/api/contacts/5")).andExpect(status().isNoContent());

        verify(contactService).delete(USER_ID, 5L);
    }
}
