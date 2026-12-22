package com.contactmanager.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import org.hibernate.annotations.OnDelete;
import org.hibernate.annotations.OnDeleteAction;

/** A labelled email address of a contact (work, personal, ...). */
@Entity
@Table(name = "contact_emails")
public class ContactEmail {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "contact_id", nullable = false)
    @OnDelete(action = OnDeleteAction.CASCADE)
    private Contact contact;

    @Enumerated(EnumType.STRING)
    @Column(name = "label", nullable = false, length = 20)
    private EmailLabel label;

    @Column(name = "address", nullable = false, length = 254)
    private String address;

    protected ContactEmail() {
        // required by JPA
    }

    public ContactEmail(EmailLabel label, String address) {
        this.label = label;
        this.address = address;
    }

    void setContact(Contact contact) {
        this.contact = contact;
    }

    public Long getId() {
        return id;
    }

    public EmailLabel getLabel() {
        return label;
    }

    public String getAddress() {
        return address;
    }
}
