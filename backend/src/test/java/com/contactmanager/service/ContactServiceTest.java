package com.contactmanager.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import com.contactmanager.dto.ContactRequest;
import com.contactmanager.dto.ContactResponse;
import com.contactmanager.dto.EmailDto;
import com.contactmanager.dto.PageResponse;
import com.contactmanager.dto.PhoneDto;
import com.contactmanager.entity.Contact;
import com.contactmanager.entity.ContactEmail;
import com.contactmanager.entity.EmailLabel;
import com.contactmanager.entity.PhoneLabel;
import com.contactmanager.entity.User;
import com.contactmanager.exception.ResourceNotFoundException;
import com.contactmanager.repository.ContactRepository;
import com.contactmanager.repository.UserRepository;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

@ExtendWith(MockitoExtension.class)
class ContactServiceTest {

    private static final Long OWNER_ID = 1L;

    @Mock
    private ContactRepository contactRepository;
    @Mock
    private UserRepository userRepository;
    @InjectMocks
    private ContactService contactService;

    private final User owner = new User("Ali", "Khan", "ali@example.com", null, "hash");

    private Contact contact(String first, String last) {
        Contact contact = new Contact(owner);
        contact.setFirstName(first);
        contact.setLastName(last);
        return contact;
    }

    private ContactRequest request(String first, String last) {
        return new ContactRequest(first, last, "Engineer",
                List.of(new EmailDto(EmailLabel.WORK, "Ann@Acme.com")),
                List.of(new PhoneDto(PhoneLabel.MOBILE, "+923001234567")));
    }

    @Test
    void searchWithoutTermListsAllContactsOfTheOwner() {
        Contact ann = contact("Ann", "Lee");
        when(contactRepository.findByOwnerId(eq(OWNER_ID), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of(ann), PageRequest.of(0, 10), 1));

        PageResponse<ContactResponse> page = contactService.search(OWNER_ID, "  ", 0, 10, "lastName", "asc");

        assertThat(page.content()).hasSize(1);
        assertThat(page.content().get(0).firstName()).isEqualTo("Ann");
        assertThat(page.totalElements()).isEqualTo(1);
        verify(contactRepository, never()).search(any(), any(), any());
    }

    @Test
    void searchWithTermEscapesLikeWildcards() {
        when(contactRepository.search(eq(OWNER_ID), any(String.class), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of()));

        contactService.search(OWNER_ID, "  50%_Off! ", 0, 10, "lastName", "asc");

        ArgumentCaptor<String> pattern = ArgumentCaptor.forClass(String.class);
        verify(contactRepository).search(eq(OWNER_ID), pattern.capture(), any(Pageable.class));
        assertThat(pattern.getValue()).isEqualTo("%50!%!_off!!%");
    }

    @Test
    void pageNumberAndSizeAreClamped() {
        when(contactRepository.findByOwnerId(eq(OWNER_ID), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of()));

        contactService.search(OWNER_ID, null, -5, 1000, "lastName", "asc");

        ArgumentCaptor<Pageable> pageable = ArgumentCaptor.forClass(Pageable.class);
        verify(contactRepository).findByOwnerId(eq(OWNER_ID), pageable.capture());
        assertThat(pageable.getValue().getPageNumber()).isZero();
        assertThat(pageable.getValue().getPageSize()).isEqualTo(ContactService.MAX_PAGE_SIZE);
    }

    @Test
    void hugePageNumbersStayWithinTheDatabaseOffsetRange() {
        when(contactRepository.findByOwnerId(eq(OWNER_ID), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of()));

        contactService.search(OWNER_ID, null, Integer.MAX_VALUE, 100, "lastName", "asc");

        ArgumentCaptor<Pageable> pageable = ArgumentCaptor.forClass(Pageable.class);
        verify(contactRepository).findByOwnerId(eq(OWNER_ID), pageable.capture());
        assertThat(pageable.getValue().getOffset()).isLessThanOrEqualTo(Integer.MAX_VALUE);
    }

    @Test
    void unknownSortFieldFallsBackToLastName() {
        when(contactRepository.findByOwnerId(eq(OWNER_ID), any(Pageable.class)))
                .thenReturn(new PageImpl<>(List.of()));

        contactService.search(OWNER_ID, null, 0, 10, "owner.passwordHash", "desc");

        ArgumentCaptor<Pageable> pageable = ArgumentCaptor.forClass(Pageable.class);
        verify(contactRepository).findByOwnerId(eq(OWNER_ID), pageable.capture());
        assertThat(pageable.getValue().getSort().getOrderFor("owner.passwordHash")).isNull();
        assertThat(pageable.getValue().getSort().getOrderFor("lastName")).isNotNull();
        assertThat(pageable.getValue().getSort().getOrderFor("lastName").isDescending()).isTrue();
    }

    @Test
    void likePatternIsLowerCasedAndWrapped() {
        assertThat(ContactService.toLikePattern("AnN")).isEqualTo("%ann%");
        assertThat(ContactService.toLikePattern("[x]")).isEqualTo("%![x]%");
    }

    @Test
    void createStoresTheContactForTheOwnerWithNormalisedEmails() {
        when(userRepository.getReferenceById(OWNER_ID)).thenReturn(owner);
        when(contactRepository.save(any(Contact.class))).thenAnswer(invocation -> invocation.getArgument(0));

        ContactResponse response = contactService.create(OWNER_ID, request("  Ann ", "Lee"));

        ArgumentCaptor<Contact> saved = ArgumentCaptor.forClass(Contact.class);
        verify(contactRepository).save(saved.capture());
        assertThat(saved.getValue().getOwner()).isSameAs(owner);
        assertThat(response.firstName()).isEqualTo("Ann");
        assertThat(response.title()).isEqualTo("Engineer");
        assertThat(response.emails()).containsExactly(new EmailDto(EmailLabel.WORK, "ann@acme.com"));
        assertThat(response.phones()).containsExactly(new PhoneDto(PhoneLabel.MOBILE, "+923001234567"));
    }

    @Test
    void blankTitleIsStoredAsNull() {
        when(userRepository.getReferenceById(OWNER_ID)).thenReturn(owner);
        when(contactRepository.save(any(Contact.class))).thenAnswer(invocation -> invocation.getArgument(0));

        ContactResponse response = contactService.create(OWNER_ID,
                new ContactRequest("Ann", "Lee", "   ", null, null));

        assertThat(response.title()).isNull();
        assertThat(response.emails()).isEmpty();
        assertThat(response.phones()).isEmpty();
    }

    @Test
    void getReturnsTheContact() {
        when(contactRepository.findByIdAndOwnerId(5L, OWNER_ID)).thenReturn(Optional.of(contact("Ann", "Lee")));

        assertThat(contactService.get(OWNER_ID, 5L).lastName()).isEqualTo("Lee");
    }

    @Test
    void getFailsForMissingOrForeignContacts() {
        when(contactRepository.findByIdAndOwnerId(9L, OWNER_ID)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> contactService.get(OWNER_ID, 9L))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("9");
    }

    @Test
    void updateReplacesFieldsAndCollections() {
        Contact existing = contact("Ann", "Lee");
        existing.addEmail(new ContactEmail(EmailLabel.OTHER, "old@mail.com"));
        when(contactRepository.findByIdAndOwnerIdForUpdate(5L, OWNER_ID)).thenReturn(Optional.of(existing));
        when(contactRepository.save(any(Contact.class))).thenAnswer(invocation -> invocation.getArgument(0));

        ContactResponse response = contactService.update(OWNER_ID, 5L, request("Anna", "Leigh"));

        assertThat(response.firstName()).isEqualTo("Anna");
        assertThat(response.lastName()).isEqualTo("Leigh");
        assertThat(response.emails()).containsExactly(new EmailDto(EmailLabel.WORK, "ann@acme.com"));
        assertThat(existing.getUpdatedAt()).isNotNull();
    }

    @Test
    void updateFailsForMissingContacts() {
        when(contactRepository.findByIdAndOwnerIdForUpdate(9L, OWNER_ID)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> contactService.update(OWNER_ID, 9L, request("Ann", "Lee")))
                .isInstanceOf(ResourceNotFoundException.class);
        verify(contactRepository, never()).save(any(Contact.class));
    }

    @Test
    void deleteRemovesTheOwnedContact() {
        Contact existing = contact("Ann", "Lee");
        when(contactRepository.findByIdAndOwnerIdForUpdate(5L, OWNER_ID)).thenReturn(Optional.of(existing));

        contactService.delete(OWNER_ID, 5L);

        verify(contactRepository).delete(existing);
    }

    @Test
    void changesAreAuditedOnlyAfterCommit() {
        when(contactRepository.findByIdAndOwnerIdForUpdate(5L, OWNER_ID))
                .thenReturn(Optional.of(contact("Ann", "Lee")));
        Logger audit = (Logger) LoggerFactory.getLogger("CONTACT_AUDIT");
        ListAppender<ILoggingEvent> events = new ListAppender<>();
        events.start();
        audit.addAppender(events);
        TransactionSynchronizationManager.initSynchronization();
        try {
            contactService.delete(OWNER_ID, 5L);
            assertThat(events.list).isEmpty();

            TransactionSynchronizationManager.getSynchronizations().forEach(TransactionSynchronization::afterCommit);
            assertThat(events.list).extracting(ILoggingEvent::getFormattedMessage)
                    .containsExactly("event=CONTACT_DELETED userId=1 contactId=5");
        } finally {
            TransactionSynchronizationManager.clearSynchronization();
            audit.detachAppender(events);
        }
    }

    @Test
    void deleteFailsForMissingContacts() {
        when(contactRepository.findByIdAndOwnerIdForUpdate(9L, OWNER_ID)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> contactService.delete(OWNER_ID, 9L)).isInstanceOf(ResourceNotFoundException.class);
        verify(contactRepository, never()).delete(any(Contact.class));
    }
}
