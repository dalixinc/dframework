package com.dframework.tracker.page;

import com.dframework.tracker.AccessFlag;
import com.dframework.tracker.Screen;
import com.dframework.tracker.Session;
import com.dframework.tracker.Tracker;
import com.dframework.tracker.data.Address;
import com.dframework.tracker.data.Choice;
import com.dframework.tracker.data.Customer;
import com.dframework.tracker.data.Lookup;
import com.dframework.tracker.data.TrackerStore;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Add Cust, as Tracker Two's {@code frmCustomerDetails} was: a customer's names, numbers, group, industry, area and
 * addresses, with their contacts. Changing customers needs Edit Customers; their status, Delete Customers.
 */
public final class CustomerPage extends Page {

    public static final String PICK = "pick", TRADING = "trading", REGISTERED = "registered", KNOWN_AS = "knownAs",
            PHONE1 = "phone1", PHONE2 = "phone2", FAX = "fax", EMAIL = "email", VAT = "vat", ACCOUNT = "account",
            GROUP = "group", INDUSTRY = "industry", AREA = "area", STATUS = "status", CONTACTS = "contacts";

    private final Session me;
    private final AddressFields street = new AddressFields("street.");
    private final AddressFields postal = new AddressFields("postal.");

    public CustomerPage(Tracker tracker, Session me) {
        super(tracker);
        this.me = me;
    }

    @Override
    public String title() {
        return "Customer Details";
    }

    @Override
    public String intro() {
        return values.id(PICK) == 0 ? "A new customer. The trading name is needed." : "Change what you need to, then save.";
    }

    @Override
    public List<Section> sections() {
        return List.of(Section.of("", Field.choice(PICK, "Customer", v -> Picks.first("New customer",
                        store.customerChoices(true)))),
                Section.twoColumns("Customer", Field.text(TRADING, "Trading name").required(),
                        Field.text(REGISTERED, "Registered name"), Field.text(KNOWN_AS, "Known as"),
                        Field.choice(STATUS, "Status", v -> store.choices(Lookup.STATUS)),
                        Field.text(PHONE1, "Telephone"), Field.text(PHONE2, "Telephone 2"), Field.text(FAX, "Fax"),
                        Field.text(EMAIL, "Email"), Field.text(VAT, "VAT number"), Field.text(ACCOUNT, "Account number"),
                        Field.choice(GROUP, "Group", v -> Picks.first("", store.choices(Lookup.GROUP))),
                        Field.choice(INDUSTRY, "Industry", v -> Picks.first("", store.choices(Lookup.INDUSTRY))),
                        Field.choice(AREA, "Area", v -> Picks.first("", store.choices(Lookup.AREA)))),
                street.section("Street address", store), postal.section("Postal address", store));
    }

    @Override
    public List<Table> tables() {
        return List.of(new Table(CONTACTS, "Contacts", List.of(new Column("name", "Name", 20),
                new Column("phone", "Telephone", 14), new Column("email", "Email", 24)), v -> contacts(),
                "No contacts yet.", "contact"));
    }

    @Override
    public List<Action> actions() {
        return List.of(Action.primary("save", "Save", v -> save()), Action.normal("new", "New customer", v -> clear()),
                Action.normal("contact", "Open contact", v -> openContact()));
    }

    @Override
    public void opened() {
        clear();
    }

    @Override
    public Outcome request(Map<String, Object> request) throws Exception {
        if (request.get("customer") instanceof Integer id) {
            values.put(PICK, id);
            return changed(PICK);
        }
        return Outcome.NOTHING;
    }

    @Override
    public Outcome changed(String key) throws Exception {
        if (key.equals(PICK)) {
            Customer customer = store.customer(values.id(PICK)).orElse(null);
            if (customer == null) {
                return clear();
            }
            values.put(TRADING, customer.tradingName()).put(REGISTERED, customer.registeredName())
                    .put(KNOWN_AS, customer.knownAs()).put(PHONE1, customer.telephone1()).put(PHONE2, customer.telephone2())
                    .put(FAX, customer.fax()).put(EMAIL, customer.email()).put(VAT, customer.vatNumber())
                    .put(ACCOUNT, customer.accountNumber()).put(GROUP, customer.groupId())
                    .put(INDUSTRY, customer.industryId()).put(AREA, customer.areaId()).put(STATUS, customer.statusId());
            street.show(values, customer.street());
            postal.show(values, customer.postal());
        }
        return Outcome.NOTHING;
    }

    @Override
    public Set<String> locked() {
        Set<String> locked = new HashSet<>();
        if (!me.may(AccessFlag.EDIT_CUSTOMERS)) {
            locked.addAll(List.of(TRADING, REGISTERED, KNOWN_AS, PHONE1, PHONE2, FAX, EMAIL, VAT, ACCOUNT, GROUP, INDUSTRY,
                    AREA, STATUS));
            locked.addAll(Arrays.asList(street.keys()));
            locked.addAll(Arrays.asList(postal.keys()));
        }
        if (!me.may(AccessFlag.DELETE_CUSTOMERS)) {
            locked.add(STATUS);
        }
        return locked;
    }

    @Override
    public Set<String> disabled() {
        Set<String> disabled = new HashSet<>();
        if (!me.may(AccessFlag.EDIT_CUSTOMERS)) {
            disabled.addAll(List.of("save", "new"));
        }
        if (values.id(CONTACTS) == 0 || !me.may(Screen.ADD_CONTACT)) {
            disabled.add("contact");
        }
        return disabled;
    }

    private Outcome clear() {
        values.clear(PICK, TRADING, REGISTERED, KNOWN_AS, PHONE1, PHONE2, FAX, EMAIL, VAT, ACCOUNT, GROUP, INDUSTRY, AREA,
                CONTACTS);
        values.put(STATUS, TrackerStore.ACTIVE);
        street.show(values, Address.EMPTY);
        postal.show(values, Address.EMPTY);
        return Outcome.NOTHING;
    }

    private Outcome save() throws Exception {
        String missing = missing(TRADING);
        if (!missing.isEmpty()) {
            return Outcome.problem(missing);
        }
        int id = values.id(PICK);
        int saved = store.saveCustomer(new Customer(id, values.text(TRADING), values.text(REGISTERED), values.text(KNOWN_AS),
                values.text(PHONE1), values.text(PHONE2), values.text(FAX), values.text(EMAIL), values.text(VAT),
                values.text(ACCOUNT), values.id(GROUP), values.id(INDUSTRY), values.id(AREA),
                values.id(STATUS) == 0 ? TrackerStore.ACTIVE : values.id(STATUS), street.read(values), postal.read(values)));
        values.put(PICK, saved);
        changed(PICK);
        return Outcome.done((id == 0 ? "Added " : "Saved ") + values.text(TRADING) + ".");
    }

    private Outcome openContact() {
        int id = values.id(CONTACTS);
        return id == 0 ? Outcome.problem("Choose a contact first.")
                : Outcome.open(Screen.ADD_CONTACT.pluginId(), Map.of("contact", id));
    }

    private List<Row> contacts() throws java.sql.SQLException {
        List<Row> rows = new ArrayList<>();
        for (Choice choice : values.id(PICK) == 0 ? List.<Choice>of() : store.contactsOf(values.id(PICK))) {
            var contact = store.contact(choice.id()).orElseThrow();
            Map<String, Object> cells = new LinkedHashMap<>();
            cells.put("name", contact.wholeName());
            cells.put("phone", contact.workPhone());
            cells.put("email", contact.email());
            rows.add(Row.of(contact.id(), cells));
        }
        return rows;
    }
}
