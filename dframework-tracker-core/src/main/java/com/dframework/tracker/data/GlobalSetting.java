package com.dframework.tracker.data;

/**
 * Settings for everyone who uses the database, kept in its {@code GlobalSettings} table, as Tracker Two kept them.
 * Settings for one computer are in {@link com.dframework.tracker.TrackerSettings}.
 */
public enum GlobalSetting {
    SHOW_DELETED_CUSTOMERS("ShowDeletedCustomers", "0", "Show deleted customers in the Customer List"),
    SHOW_DELETED_CONTACTS("ShowDeletedContacts", "0", "Show deleted contacts in the Contact List"),
    SHOW_DELETED_EMPLOYEES("ShowDeletedEmployees", "0", "Show deleted users in the User List"),
    EDITABLE_COMMENTS("Editablecomments", "0", "Let a call's description be changed after it's logged"),
    SHOW_GRIDS("ShowGrids", "1", "Show grid lines in My Calls");

    private final String key;
    private final String byDefault;
    private final String description;

    GlobalSetting(String key, String byDefault, String description) {
        this.key = key;
        this.byDefault = byDefault;
        this.description = description;
    }

    /** Its name in the table, as Tracker Two named it. */
    public String key() {
        return key;
    }

    public String byDefault() {
        return byDefault;
    }

    public String description() {
        return description;
    }
}
