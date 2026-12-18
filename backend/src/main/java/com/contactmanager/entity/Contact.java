package com.contactmanager.entity;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import org.hibernate.annotations.Nationalized;
import org.hibernate.annotations.OnDelete;
import org.hibernate.annotations.OnDeleteAction;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** A contact in a user's address book. Every contact belongs to exactly one user. */
@Entity
@Table(name = "contacts", indexes = {
        @Index(name = "ix_contacts_owner_name", columnList = "owner_id, last_name, first_name")
})
public class Contact {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "owner_id", nullable = false, updatable = false)
    @OnDelete(action = OnDeleteAction.CASCADE)
    private User owner;

    @Column(name = "first_name", nullable = false, length = 100)
    @Nationalized
    private String firstName;

    @Column(name = "last_name", nullable = false, length = 100)
    @Nationalized
    private String lastName;

    @Column(name = "title", length = 150)
    @Nationalized
    private String title;

    @OneToMany(mappedBy = "contact", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("id ASC")
    private List<ContactEmail> emails = new ArrayList<>();

    @OneToMany(mappedBy = "contact", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("id ASC")
    private List<ContactPhone> phones = new ArrayList<>();

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected Contact() {
        // required by JPA
    }

    public Contact(User owner) {
        this.owner = owner;
    }

    @PrePersist
    void onCreate() {
        Instant now = Instant.now();
        this.createdAt = now;
        this.updatedAt = now;
    }

    /** Marks the contact as modified, even when only its email/phone collections changed. */
    public void touch() {
        this.updatedAt = Instant.now();
    }

    public void addEmail(ContactEmail email) {
        email.setContact(this);
        this.emails.add(email);
    }

    public void clearEmails() {
        this.emails.clear();
    }

    public void addPhone(ContactPhone phone) {
        phone.setContact(this);
        this.phones.add(phone);
    }

    public void clearPhones() {
        this.phones.clear();
    }

    public Long getId() {
        return id;
    }

    public User getOwner() {
        return owner;
    }

    public String getFirstName() {
        return firstName;
    }

    public void setFirstName(String firstName) {
        this.firstName = firstName;
    }

    public String getLastName() {
        return lastName;
    }

    public void setLastName(String lastName) {
        this.lastName = lastName;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public List<ContactEmail> getEmails() {
        return Collections.unmodifiableList(emails);
    }

    public List<ContactPhone> getPhones() {
        return Collections.unmodifiableList(phones);
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
