package com.kbank.ui.model;

/**
 * Request body for PUT /api/customers/me.
 * <p>
 * Mirrors the backend {@code UpdateCustomerRequest}: first and last name are
 * required, the remaining fields are optional. Validation is performed by the
 * backend; this object only carries the values the user entered.
 */
public class CustomerProfileUpdate {

    private String firstName;
    private String middleName;
    private String lastName;
    private String phone;
    private String address;

    public CustomerProfileUpdate() {
    }

    public String getFirstName() {
        return firstName;
    }

    public void setFirstName(String firstName) {
        this.firstName = firstName;
    }

    public String getMiddleName() {
        return middleName;
    }

    public void setMiddleName(String middleName) {
        this.middleName = middleName;
    }

    public String getLastName() {
        return lastName;
    }

    public void setLastName(String lastName) {
        this.lastName = lastName;
    }

    public String getPhone() {
        return phone;
    }

    public void setPhone(String phone) {
        this.phone = phone;
    }

    public String getAddress() {
        return address;
    }

    public void setAddress(String address) {
        this.address = address;
    }
}
