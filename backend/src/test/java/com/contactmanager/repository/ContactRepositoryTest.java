package com.contactmanager.repository;

import static org.assertj.core.api.Assertions.assertThat;

import com.contactmanager.entity.Contact;
import com.contactmanager.entity.ContactEmail;
import com.contactmanager.entity.ContactPhone;
import com.contactmanager.entity.EmailLabel;
import com.contactmanager.entity.PhoneLabel;
import com.contactmanager.entity.User;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.test.context.ActiveProfiles;

@DataJpaTest
@ActiveProfiles("test")
class ContactRepositoryTest {

    private static final Pageable FIRST_PAGE = PageRequest.of(0, 10, Sort.by("lastName"));

    @Autowired
    private ContactRepository contactRepository;
    @Autowired
    private UserRepository userRepository;
    @Autowired
    private TestEntityManager entityManager;

    private User alice;
    private User bob;

    @BeforeEach
    void setUp() {
        alice = userRepository.save(new User("Alice", "Owner", "alice@example.com", null, "hash"));
        bob = userRepository.save(new User("Bob", "Owner", "bob@example.com", null, "hash"));
    }

    private Contact saveContact(User owner, String first, String last) {
        Contact contact = new Contact(owner);
        contact.setFirstName(first);
        contact.setLastName(last);
        return contactRepository.save(contact);
    }

    private static List<String> names(Page<Contact> page) {
        return page.getContent().stream().map(c -> c.getFirstName() + " " + c.getLastName()).toList();
    }

    private long count(String entityName) {
        return entityManager.getEntityManager()
                .createQuery("select count(e) from " + entityName + " e", Long.class)
                .getSingleResult();
    }

    private Contact contactWithDetails() {
        Contact contact = new Contact(alice);
        contact.setFirstName("Ann");
        contact.setLastName("Lee");
        contact.addEmail(new ContactEmail(EmailLabel.WORK, "ann@acme.com"));
        contact.addEmail(new ContactEmail(EmailLabel.PERSONAL, "ann@mail.com"));
        contact.addPhone(new ContactPhone(PhoneLabel.MOBILE, "+923001234567"));
        return contact;
    }

    @Test
    void searchMatchesFirstNameLastNameAndFullNameIgnoringCase() {
        saveContact(alice, "Ann", "Lee");
        saveContact(alice, "Ben", "Stone");
        saveContact(alice, "Carla", "Lee-Stone");

        assertThat(names(contactRepository.search(alice.getId(), "%ann%", FIRST_PAGE))).containsExactly("Ann Lee");
        assertThat(names(contactRepository.search(alice.getId(), "%stone%", FIRST_PAGE)))
                .containsExactlyInAnyOrder("Ben Stone", "Carla Lee-Stone");
        assertThat(names(contactRepository.search(alice.getId(), "%ann l%", FIRST_PAGE))).containsExactly("Ann Lee");
        assertThat(names(contactRepository.search(alice.getId(), "%ben stone%", FIRST_PAGE)))
                .containsExactly("Ben Stone");
        assertThat(names(contactRepository.search(alice.getId(), "%zzz%", FIRST_PAGE))).isEmpty();
    }

    @Test
    void searchOnlyReturnsContactsOfTheGivenOwner() {
        saveContact(alice, "Ann", "Lee");
        saveContact(bob, "Ann", "Other");

        assertThat(names(contactRepository.search(alice.getId(), "%ann%", FIRST_PAGE))).containsExactly("Ann Lee");
        assertThat(names(contactRepository.search(bob.getId(), "%ann%", FIRST_PAGE))).containsExactly("Ann Other");
    }

    @Test
    void searchTreatsEscapedWildcardsLiterally() {
        saveContact(alice, "100%", "Club");
        saveContact(alice, "1000", "Club");

        assertThat(names(contactRepository.search(alice.getId(), "%100!%%", FIRST_PAGE))).containsExactly("100% Club");
    }

    @Test
    void findByIdAndOwnerIdHidesForeignContacts() {
        Contact annsContact = saveContact(alice, "Ann", "Lee");

        assertThat(contactRepository.findByIdAndOwnerId(annsContact.getId(), alice.getId())).isPresent();
        assertThat(contactRepository.findByIdAndOwnerId(annsContact.getId(), bob.getId())).isEmpty();
    }

    @Test
    void listIsPaginatedAndSortedByLastName() {
        for (int i = 0; i < 15; i++) {
            saveContact(alice, "First" + i, String.format("Last%02d", i));
        }
        saveContact(bob, "Other", "Person");

        Page<Contact> secondPage = contactRepository.findByOwnerId(alice.getId(),
                PageRequest.of(1, 10, Sort.by("lastName")));

        assertThat(secondPage.getTotalElements()).isEqualTo(15);
        assertThat(secondPage.getTotalPages()).isEqualTo(2);
        assertThat(secondPage.getContent()).hasSize(5);
        assertThat(secondPage.getContent().get(0).getLastName()).isEqualTo("Last10");
        assertThat(contactRepository.countByOwnerId(alice.getId())).isEqualTo(15);
    }

    @Test
    void exportOrderIsLastNameThenFirstName() {
        saveContact(alice, "Zoe", "Adams");
        saveContact(alice, "Amy", "Adams");
        saveContact(alice, "Bob", "Baker");

        List<Contact> ordered = contactRepository.findByOwnerIdOrderByLastNameAscFirstNameAsc(alice.getId());

        assertThat(ordered).extracting(Contact::getFirstName).containsExactly("Amy", "Zoe", "Bob");
    }

    @Test
    void emailsAndPhonesArePersistedInInsertionOrder() {
        Long id = contactRepository.saveAndFlush(contactWithDetails()).getId();
        entityManager.clear();

        Contact reloaded = contactRepository.findById(id).orElseThrow();

        assertThat(reloaded.getEmails()).extracting(ContactEmail::getAddress)
                .containsExactly("ann@acme.com", "ann@mail.com");
        assertThat(reloaded.getEmails()).extracting(ContactEmail::getLabel)
                .containsExactly(EmailLabel.WORK, EmailLabel.PERSONAL);
        assertThat(reloaded.getPhones()).extracting(ContactPhone::getNumber).containsExactly("+923001234567");
        assertThat(reloaded.getCreatedAt()).isNotNull();
        assertThat(reloaded.getUpdatedAt()).isNotNull();
    }

    @Test
    void replacingEmailsRemovesTheOldRows() {
        Contact contact = contactRepository.saveAndFlush(contactWithDetails());
        assertThat(count("ContactEmail")).isEqualTo(2);

        contact.clearEmails();
        contact.addEmail(new ContactEmail(EmailLabel.OTHER, "new@mail.com"));
        contactRepository.saveAndFlush(contact);
        entityManager.clear();

        assertThat(count("ContactEmail")).isEqualTo(1);
    }

    @Test
    void deletingAContactDeletesItsEmailsAndPhones() {
        Contact contact = contactRepository.saveAndFlush(contactWithDetails());

        contactRepository.delete(contact);
        contactRepository.flush();
        entityManager.clear();

        assertThat(count("Contact")).isZero();
        assertThat(count("ContactEmail")).isZero();
        assertThat(count("ContactPhone")).isZero();
    }

    @Test
    void deletingAUserDeletesTheirContactsAndDetails() {
        contactRepository.saveAndFlush(contactWithDetails());

        Long userId = alice.getId();
        entityManager.clear();
        userRepository.deleteById(userId);
        userRepository.flush();
        entityManager.clear();

        assertThat(count("User")).isEqualTo(1);
        assertThat(count("Contact")).isZero();
        assertThat(count("ContactEmail")).isZero();
        assertThat(count("ContactPhone")).isZero();
    }
}
