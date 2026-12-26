package com.dframework.tracker.data;

/** A street or postal address. Ids are 0 when not chosen. */
public record Address(int id, String line1, String line2, String line3, String postCode, int provinceId, int countryId) {

    public static final Address EMPTY = new Address(0, "", "", "", "", 0, 0);

    public Address withId(int newId) {
        return new Address(newId, line1, line2, line3, postCode, provinceId, countryId);
    }

    public boolean isBlank() {
        return line1.isBlank() && line2.isBlank() && line3.isBlank() && postCode.isBlank();
    }
}
