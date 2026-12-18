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

/** A labelled phone number of a contact (work, home, personal, ...). */
@Entity
@Table(name = "contact_phones")
public class ContactPhone {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "contact_id", nullable = false)
    @OnDelete(action = OnDeleteAction.CASCADE)
    private Contact contact;

    @Enumerated(EnumType.STRING)
    @Column(name = "label", nullable = false, length = 20)
    private PhoneLabel label;

    @Column(name = "phone_number", nullable = false, length = 25)
    private String number;

    protected ContactPhone() {
        // required by JPA
    }

    public ContactPhone(PhoneLabel label, String number) {
        this.label = label;
        this.number = number;
    }

    void setContact(Contact contact) {
        this.contact = contact;
    }

    public Long getId() {
        return id;
    }

    public PhoneLabel getLabel() {
        return label;
    }

    public String getNumber() {
        return number;
    }
}
