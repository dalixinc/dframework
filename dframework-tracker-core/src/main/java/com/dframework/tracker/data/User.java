package com.dframework.tracker.data;

/**
 * Someone who uses Tracker Three: an {@code Employee} with an {@code AccessControl} login. Ids are 0 when new.
 */
public record User(int id, String number, int titleId, String firstName, String lastName, String friendlyName,
        String extension, String cellPhone, String email, int statusId, Address address, String loginName,
        int templateId, boolean enabled) {

    public String wholeName() {
        return (firstName + " " + lastName).trim();
    }
}
