package com.rbdip.bookstore.customer;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "customers")
public class Customer {

    private static final int NAME_LENGTH = 255;
    private static final int ADDRESS_LENGTH = 500;
    private static final int PHONE_LENGTH = 50;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "first_name", nullable = false, length = NAME_LENGTH)
    private String firstName;

    @Column(name = "last_name", length = NAME_LENGTH)
    private String lastName;

    @Column(length = ADDRESS_LENGTH)
    private String address;

    @Column(length = PHONE_LENGTH)
    private String phone;

    protected Customer() {
    }

    public Customer(String fullName, String address, String phone) {
        setFullName(fullName);
        this.address = address;
        this.phone = phone;
    }

    public Long getId() {
        return id;
    }

    public String getFullName() {
        return concatName(firstName, lastName);
    }

    public String getFirstName() {
        return firstName;
    }

    public String getLastName() {
        return lastName;
    }

    public String getAddress() {
        return address;
    }

    public String getPhone() {
        return phone;
    }

    private void setFullName(String fullName) {
        String normalizedName = fullName.trim();
        int separator = normalizedName.indexOf(' ');
        firstName = separator < 0 ? normalizedName : normalizedName.substring(0, separator);
        lastName = separator < 0 ? null : normalizedName.substring(separator + 1).trim();
        if (lastName != null && lastName.isEmpty()) {
            lastName = null;
        }
    }

    private String concatName(String first, String last) {
        return last == null || last.isBlank() ? first : first + " " + last;
    }
}