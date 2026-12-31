package com.contactmanager.mapper;

import com.contactmanager.dto.ContactRequest;
import com.contactmanager.dto.ContactResponse;
import com.contactmanager.dto.EmailDto;
import com.contactmanager.dto.PhoneDto;
import com.contactmanager.entity.Contact;
import com.contactmanager.entity.ContactEmail;
import com.contactmanager.entity.ContactPhone;
import java.util.List;
import java.util.Locale;

/** Converts between {@link Contact} entities and DTOs. Must be called inside a transaction (lazy collections). */
public final class ContactMapper {

    private ContactMapper() {
    }

    public static ContactResponse toResponse(Contact contact) {
        List<EmailDto> emails = contact.getEmails().stream()
                .map(e -> new EmailDto(e.getLabel(), e.getAddress()))
                .toList();
        List<PhoneDto> phones = contact.getPhones().stream()
                .map(p -> new PhoneDto(p.getLabel(), p.getNumber()))
                .toList();
        return new ContactResponse(contact.getId(), contact.getFirstName(), contact.getLastName(),
                contact.getTitle(), emails, phones, contact.getCreatedAt(), contact.getUpdatedAt());
    }

    /** Copies the request onto the entity, replacing all emails and phones. */
    public static void apply(Contact contact, ContactRequest request) {
        contact.setFirstName(request.firstName().trim());
        contact.setLastName(request.lastName().trim());
        contact.setTitle(blankToNull(request.title()));

        contact.clearEmails();
        for (EmailDto email : orEmpty(request.emails())) {
            contact.addEmail(new ContactEmail(email.label(), email.address().trim().toLowerCase(Locale.ROOT)));
        }

        contact.clearPhones();
        for (PhoneDto phone : orEmpty(request.phones())) {
            contact.addPhone(new ContactPhone(phone.label(), phone.number().trim()));
        }
        contact.touch();
    }

    private static String blankToNull(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return value.trim();
    }

    private static <T> List<T> orEmpty(List<T> list) {
        return list == null ? List.of() : list;
    }
}
