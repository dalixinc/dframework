package com.dframework.tracker.page;

import com.dframework.tracker.AccessFlag;
import com.dframework.tracker.Session;
import com.dframework.tracker.Tracker;
import com.dframework.tracker.data.Address;
import com.dframework.tracker.data.Contact;
import com.dframework.tracker.data.Lookup;
import com.dframework.tracker.data.TrackerStore;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Add Contact, as Tracker Two's {@code frmContactDetails} was: someone at a customer, with their phones and address.
 * Changing contacts needs Edit Contacts; their status, Delete Contacts.
 */
public final class ContactPage extends Page {

    public static final String CUSTOMER = "customer", PICK = "pick", TITLE = "title", FIRST = "first", LAST = "last",
            WORK = "work", HOME = "home", CELL = "cell", EMAIL = "email", ACCOUNT = "account", STATUS = "status";

    private final Session me;
    private final AddressFields address = new AddressFields("address.");

    public ContactPage(Tracker tracker, Session me) {
        super(tracker);
        this.me = me;
    }

    @Override
    public String title() {
        return "Contact Details";
    }

    @Override
    public String intro() {
        return "Choose the customer first. Then choose one of their contacts, or New contact.";
    }

    @Override
    public List<Section> sections() {
        return List.of(Section.twoColumns("", Field.choice(CUSTOMER, "Customer", v -> Picks.first("",
                                store.customerChoices(true))).required(),
                        Field.choice(PICK, "Contact", v -> Picks.first("New contact", store.contactsOf(v.id(CUSTOMER))))),
                Section.twoColumns("Contact", Field.choice(TITLE, "Title", v -> Picks.first("", store.choices(Lookup.TITLE))),
                        Field.choice(STATUS, "Status", v -> store.choices(Lookup.STATUS)),
                        Field.text(FIRST, "First name"), Field.text(LAST, "Last name").required(),
                        Field.text(WORK, "Work phone"), Field.text(HOME, "Home phone"), Field.text(CELL, "Cellphone"),
                        Field.text(EMAIL, "Email"), Field.text(ACCOUNT, "Account number")),
                address.section("Address", store));
    }

    @Override
    public List<Action> actions() {
        return List.of(Action.primary("save", "Save", v -> save()), Action.normal("new", "New contact", v -> clear(false)));
    }

    @Override
    public void opened() {
        clear(true);
    }

    @Override
    public Outcome request(Map<String, Object> request) throws Exception {
        if (request.get("contact") instanceof Integer id) {
            Contact contact = store.contact(id).orElse(null);
            if (contact == null) {
                return Outcome.problem("There's no such contact.");
            }
            values.put(CUSTOMER, contact.customerId()).put(PICK, id);
            return changed(PICK);
        }
        return Outcome.NOTHING;
    }

    @Override
    public Outcome changed(String key) throws Exception {
        if (key.equals(CUSTOMER)) {
            clear(false);
        } else if (key.equals(PICK)) {
            Contact contact = store.contact(values.id(PICK)).orElse(null);
            if (contact == null) {
                clear(false);
                return Outcome.NOTHING;
            }
            values.put(TITLE, contact.titleId()).put(FIRST, contact.firstName()).put(LAST, contact.lastName())
                    .put(WORK, contact.workPhone()).put(HOME, contact.homePhone()).put(CELL, contact.cellPhone())
                    .put(EMAIL, contact.email()).put(ACCOUNT, contact.accountNumber()).put(STATUS, contact.statusId());
            address.show(values, contact.address());
        }
        return Outcome.NOTHING;
    }

    @Override
    public Set<String> locked() {
        Set<String> locked = new HashSet<>();
        if (!me.may(AccessFlag.EDIT_CONTACTS)) {
            locked.addAll(List.of(TITLE, FIRST, LAST, WORK, HOME, CELL, EMAIL, ACCOUNT, STATUS));
            locked.addAll(Arrays.asList(address.keys()));
        }
        if (!me.may(AccessFlag.DELETE_CONTACTS)) {
            locked.add(STATUS);
        }
        return locked;
    }

    @Override
    public Set<String> disabled() {
        return me.may(AccessFlag.EDIT_CONTACTS) ? Set.of() : Set.of("save", "new");
    }

    private Outcome clear(boolean customerToo) {
        if (customerToo) {
            values.clear(CUSTOMER);
        }
        values.clear(PICK, TITLE, FIRST, LAST, WORK, HOME, CELL, EMAIL, ACCOUNT);
        values.put(STATUS, TrackerStore.ACTIVE);
        address.show(values, Address.EMPTY);
        return Outcome.NOTHING;
    }

    private Outcome save() throws Exception {
        String missing = missing(CUSTOMER, LAST);
        if (!missing.isEmpty()) {
            return Outcome.problem(missing);
        }
        int id = values.id(PICK);
        int saved = store.saveContact(new Contact(id, values.id(CUSTOMER), values.id(TITLE), values.text(FIRST),
                values.text(LAST), values.text(WORK), values.text(HOME), values.text(CELL), values.text(EMAIL),
                values.text(ACCOUNT), values.id(STATUS) == 0 ? TrackerStore.ACTIVE : values.id(STATUS),
                address.read(values)));
        values.put(PICK, saved);
        changed(PICK);
        return Outcome.done((id == 0 ? "Added " : "Saved ") + (values.text(FIRST) + " " + values.text(LAST)).trim() + ".");
    }
}
