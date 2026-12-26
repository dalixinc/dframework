package com.dframework.tracker.data;

/** Someone at a customer. Ids are 0 when new or not chosen. */
public record Contact(int id, int customerId, int titleId, String firstName, String lastName, String workPhone,
        String homePhone, String cellPhone, String email, String accountNumber, int statusId, Address address) {

    public String wholeName() {
        return (firstName + " " + lastName).trim();
    }
}
