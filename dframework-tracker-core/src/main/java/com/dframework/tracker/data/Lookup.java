package com.dframework.tracker.data;

/**
 * The short lists other screens choose from, each a table of an id and a description. The last six can be changed
 * on the Edit screen, as Tracker Two's {@code frmEditSelect} changed them.
 */
public enum Lookup {
    STATUS("Status", "Status", false),
    CALL_STATUS("CallStatus", "Call status", false),
    PRIORITY("Priority", "Priority", false),
    TITLE("Title", "Title", false),
    PROVINCE("Province", "Provinces", true),
    INDUSTRY("Industry", "Industries", true),
    GROUP("CustomerGroup", "Groups", true),
    COUNTRY("Country", "Countries", true),
    CATEGORY("Category", "Categories", true),
    AREA("Area", "Areas", true);

    private final String table;
    private final String plural;
    private final boolean editable;

    Lookup(String table, String plural, boolean editable) {
        this.table = table;
        this.plural = plural;
        this.editable = editable;
    }

    public String table() {
        return table;
    }

    /** Its id column, such as "AreaAID". */
    public String idColumn() {
        return table + "AID";
    }

    /** Such as "Areas", for the Edit screen. */
    public String plural() {
        return plural;
    }

    public boolean editable() {
        return editable;
    }
}
