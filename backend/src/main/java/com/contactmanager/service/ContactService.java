package com.contactmanager.service;

import static com.contactmanager.util.Transactions.runAfterCommit;

import com.contactmanager.dto.ContactRequest;
import com.contactmanager.dto.ContactResponse;
import com.contactmanager.dto.PageResponse;
import com.contactmanager.entity.Contact;
import com.contactmanager.entity.User;
import com.contactmanager.exception.ResourceNotFoundException;
import com.contactmanager.mapper.ContactMapper;
import com.contactmanager.repository.ContactRepository;
import com.contactmanager.repository.UserRepository;
import java.util.Locale;
import java.util.Set;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Contact CRUD, search and pagination. Every operation is scoped to the owner (the signed-in user). */
@Service
public class ContactService {

    static final int MAX_PAGE_SIZE = 100;
    private static final Logger log = LoggerFactory.getLogger(ContactService.class);
    private static final Logger audit = LoggerFactory.getLogger("CONTACT_AUDIT");
    private static final Set<String> SORTABLE_FIELDS = Set.of("firstName", "lastName", "title", "createdAt");

    private final ContactRepository contactRepository;
    private final UserRepository userRepository;

    public ContactService(ContactRepository contactRepository, UserRepository userRepository) {
        this.contactRepository = contactRepository;
        this.userRepository = userRepository;
    }

    @Transactional(readOnly = true)
    public PageResponse<ContactResponse> search(Long ownerId, String query, int page, int size,
                                                String sortBy, String direction) {
        int pageSize = Math.min(Math.max(size, 1), MAX_PAGE_SIZE);
        // The database offset (page * size) must fit into an int.
        int pageNumber = Math.min(Math.max(page, 0), Integer.MAX_VALUE / pageSize);
        Pageable pageable = PageRequest.of(pageNumber, pageSize, buildSort(sortBy, direction));
        String term = query == null ? "" : query.trim();

        Page<Contact> result = term.isEmpty()
                ? contactRepository.findByOwnerId(ownerId, pageable)
                : contactRepository.search(ownerId, toLikePattern(term), pageable);

        log.debug("Listed contacts: userId={} filtered={} page={} returned={}", ownerId, !term.isEmpty(),
                pageable.getPageNumber(), result.getNumberOfElements());
        return PageResponse.from(result.map(ContactMapper::toResponse));
    }

    @Transactional(readOnly = true)
    public ContactResponse get(Long ownerId, Long contactId) {
        return ContactMapper.toResponse(contactRepository.findByIdAndOwnerId(contactId, ownerId)
                .orElseThrow(() -> notFound(contactId)));
    }

    @Transactional
    public ContactResponse create(Long ownerId, ContactRequest request) {
        User owner = userRepository.getReferenceById(ownerId);
        Contact contact = new Contact(owner);
        ContactMapper.apply(contact, request);
        Contact saved = contactRepository.save(contact);
        runAfterCommit(() -> audit.info("event=CONTACT_CREATED userId={} contactId={}", ownerId, saved.getId()));
        return ContactMapper.toResponse(saved);
    }

    @Transactional
    public ContactResponse update(Long ownerId, Long contactId, ContactRequest request) {
        Contact contact = findOwnedForUpdate(ownerId, contactId);
        ContactMapper.apply(contact, request);
        Contact saved = contactRepository.save(contact);
        runAfterCommit(() -> audit.info("event=CONTACT_UPDATED userId={} contactId={}", ownerId, contactId));
        return ContactMapper.toResponse(saved);
    }

    @Transactional
    public void delete(Long ownerId, Long contactId) {
        Contact contact = findOwnedForUpdate(ownerId, contactId);
        contactRepository.delete(contact);
        runAfterCommit(() -> audit.info("event=CONTACT_DELETED userId={} contactId={}", ownerId, contactId));
    }

    /** Locks the contact so that simultaneous changes to its emails and phones run one after the other. */
    private Contact findOwnedForUpdate(Long ownerId, Long contactId) {
        return contactRepository.findByIdAndOwnerIdForUpdate(contactId, ownerId)
                .orElseThrow(() -> notFound(contactId));
    }

    /** Also used for a contact that belongs to someone else, so its existence is not revealed. */
    private static ResourceNotFoundException notFound(Long contactId) {
        return new ResourceNotFoundException("Contact " + contactId + " was not found");
    }

    private static Sort buildSort(String sortBy, String direction) {
        String property = SORTABLE_FIELDS.contains(sortBy) ? sortBy : "lastName";
        Sort.Direction order = "desc".equalsIgnoreCase(direction) ? Sort.Direction.DESC : Sort.Direction.ASC;
        Sort primary = "lastName".equals(property) ? Sort.by(order, "lastName", "firstName") : Sort.by(order, property);
        return primary.and(Sort.by(Sort.Direction.ASC, "id"));
    }

    /** Lower-cases the term, escapes LIKE wildcards with '!' (see ContactRepository#search) and wraps it in %. */
    static String toLikePattern(String term) {
        String escaped = term.toLowerCase(Locale.ROOT)
                .replace("!", "!!")
                .replace("%", "!%")
                .replace("_", "!_")
                .replace("[", "![");
        return "%" + escaped + "%";
    }
}
