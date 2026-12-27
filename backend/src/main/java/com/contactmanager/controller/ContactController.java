package com.contactmanager.controller;

import com.contactmanager.dto.ContactRequest;
import com.contactmanager.dto.ContactResponse;
import com.contactmanager.dto.PageResponse;
import com.contactmanager.security.UserPrincipal;
import com.contactmanager.service.ContactService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/contacts")
public class ContactController {

    /** Longest possible "first last" name; a longer term cannot match anything. */
    private static final int MAX_SEARCH_LENGTH = 201;

    private final ContactService contactService;

    public ContactController(ContactService contactService) {
        this.contactService = contactService;
    }

    /** Paginated list of the signed-in user's contacts; {@code search} filters by first and/or last name. */
    @GetMapping
    public PageResponse<ContactResponse> list(@AuthenticationPrincipal UserPrincipal principal,
                                              @RequestParam(required = false)
                                              @Size(max = MAX_SEARCH_LENGTH) String search,
                                              @RequestParam(defaultValue = "0") int page,
                                              @RequestParam(defaultValue = "10") int size,
                                              @RequestParam(defaultValue = "lastName") String sortBy,
                                              @RequestParam(defaultValue = "asc") String direction) {
        return contactService.search(principal.getId(), search, page, size, sortBy, direction);
    }

    @GetMapping("/{id}")
    public ContactResponse get(@AuthenticationPrincipal UserPrincipal principal, @PathVariable Long id) {
        return contactService.get(principal.getId(), id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ContactResponse create(@AuthenticationPrincipal UserPrincipal principal,
                                  @Valid @RequestBody ContactRequest request) {
        return contactService.create(principal.getId(), request);
    }

    @PutMapping("/{id}")
    public ContactResponse update(@AuthenticationPrincipal UserPrincipal principal, @PathVariable Long id,
                                  @Valid @RequestBody ContactRequest request) {
        return contactService.update(principal.getId(), id, request);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@AuthenticationPrincipal UserPrincipal principal, @PathVariable Long id) {
        contactService.delete(principal.getId(), id);
    }
}
