package com.dframework.tracker.data;

/** A customer. Ids are 0 when new or not chosen. */
public record Customer(int id, String tradingName, String registeredName, String knownAs, String telephone1,
        String telephone2, String fax, String email, String vatNumber, String accountNumber, int groupId, int industryId,
        int areaId, int statusId, Address street, Address postal) {

    /** Its known-as name if it has one, else its trading name. */
    public String displayName() {
        return knownAs.isBlank() ? tradingName : knownAs;
    }
}
