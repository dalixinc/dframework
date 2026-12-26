package com.dframework.tracker.page;

import com.dframework.tracker.data.Address;
import com.dframework.tracker.data.Lookup;
import com.dframework.tracker.data.TrackerStore;

/** An address's fields on a page, under a prefix such as "street.". */
final class AddressFields {

    private final String prefix;
    private int id;

    AddressFields(String prefix) {
        this.prefix = prefix;
    }

    Section section(String title, TrackerStore store) {
        return Section.twoColumns(title, Field.text(prefix + "line1", "Address"), Field.text(prefix + "line2", ""),
                Field.text(prefix + "line3", "Town"), Field.text(prefix + "postCode", "Post code"),
                Field.choice(prefix + "province", "Province", v -> Picks.first("", store.choices(Lookup.PROVINCE))),
                Field.choice(prefix + "country", "Country", v -> Picks.first("", store.choices(Lookup.COUNTRY))));
    }

    void show(Values values, Address address) {
        id = address.id();
        values.put(prefix + "line1", address.line1()).put(prefix + "line2", address.line2())
                .put(prefix + "line3", address.line3()).put(prefix + "postCode", address.postCode())
                .put(prefix + "province", address.provinceId()).put(prefix + "country", address.countryId());
    }

    Address read(Values values) {
        return new Address(id, values.text(prefix + "line1"), values.text(prefix + "line2"), values.text(prefix + "line3"),
                values.text(prefix + "postCode"), values.id(prefix + "province"), values.id(prefix + "country"));
    }

    String[] keys() {
        return new String[] {prefix + "line1", prefix + "line2", prefix + "line3", prefix + "postCode",
                prefix + "province", prefix + "country"};
    }
}
