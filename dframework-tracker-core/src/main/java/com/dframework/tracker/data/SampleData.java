package com.dframework.tracker.data;

import com.dframework.tracker.AccessTemplate;
import java.sql.SQLException;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;

/**
 * A small made-up company's data, for a new database: five users (one for each access template), six customers with
 * their contacts, and some calls, comments and time sheet lines over the last few weeks. None of it comes from
 * Tracker Two's databases.
 *
 * <p>The users have no passwords. Each is asked to choose one the first time they log in.
 */
public final class SampleData {

    /** The sample logins, one for each access template, in template order. */
    public static final List<String> LOGINS = List.of("alex", "jordan", "priya", "tom", "casey");

    private SampleData() {
    }

    /** Fills a database {@link TrackerStore#create is just being created}, with dates up to now. */
    public static void fill(TrackerStore store, Clock clock) throws SQLException {
        LocalDate today = LocalDate.now(clock);
        LocalDateTime now = LocalDateTime.now(clock).withNano(0);

        for (String name : List.of("Gauteng", "Western Cape", "KwaZulu-Natal", "Eastern Cape", "Free State")) {
            store.addLookup(Lookup.PROVINCE, name);
        }
        int southAfrica = store.addLookup(Lookup.COUNTRY, "South Africa");
        store.addLookup(Lookup.COUNTRY, "United Kingdom");
        for (String name : List.of("Manufacturing", "Retail", "Health", "Transport", "Hospitality")) {
            store.addLookup(Lookup.INDUSTRY, name);
        }
        for (String name : List.of("Key Accounts", "Standard", "New Business")) {
            store.addLookup(Lookup.GROUP, name);
        }
        for (String name : List.of("North", "South", "East", "West", "Central")) {
            store.addLookup(Lookup.AREA, name);
        }

        String[][] people = {
                {"E001", "Alex", "Morgan", "Alex", "201", "alex"},
                {"E002", "Jordan", "Lee", "Jordan", "202", "jordan"},
                {"E003", "Priya", "Naidoo", "Priya", "203", "priya"},
                {"E004", "Tom", "Botha", "Tom", "204", "tom"},
                {"E005", "Casey", "Smith", "Casey", "205", "casey"}};
        int[] user = new int[people.length];
        for (int i = 0; i < people.length; i++) {
            String[] p = people[i];
            user[i] = store.saveUser(new User(0, p[0], i % 2 == 0 ? 1 : 3, p[1], p[2], p[3], p[4], "",
                    p[5] + "@tracker.example", TrackerStore.ACTIVE, Address.EMPTY, p[5],
                    AccessTemplate.values()[i].id(), true), null);
        }
        int alex = user[0], jordan = user[1], priya = user[2], tom = user[3];

        // Trading name, known as, phone, group, industry, area, province, street, town, post code
        Object[][] customers = {
                {"Harbour Lights Bakery (Pty) Ltd", "Harbour Lights", "021 555 0101", 1, 2, 2, 2, "12 Quay Road", "Cape Town", "8001"},
                {"Kestrel Engineering Works", "Kestrel", "011 555 0142", 1, 1, 1, 1, "4 Foundry Lane", "Germiston", "1401"},
                {"Blue Gum Pharmacy", "", "031 555 0177", 2, 3, 3, 3, "88 Marine Parade", "Durban", "4001"},
                {"Summit Freight Logistics", "Summit Freight", "011 555 0190", 1, 4, 5, 1, "1 Depot Street", "Kempton Park", "1619"},
                {"Oakridge Dental Practice", "Oakridge Dental", "041 555 0123", 3, 3, 4, 4, "27 Cape Road", "Gqeberha", "6001"},
                {"Riverside Guest House", "", "051 555 0168", 2, 5, 5, 5, "9 River Walk", "Bloemfontein", "9301"}};
        int[] customer = new int[customers.length];
        for (int i = 0; i < customers.length; i++) {
            Object[] c = customers[i];
            Address street = new Address(0, (String) c[7], "", (String) c[8], (String) c[9], (Integer) c[6], southAfrica);
            customer[i] = store.saveCustomer(new Customer(0, (String) c[0], (String) c[0], (String) c[1], (String) c[2], "",
                    "", "accounts@customer" + (i + 1) + ".example", "4" + (100000000 + i * 7919), "ACC" + (1001 + i),
                    (Integer) c[3], (Integer) c[4], (Integer) c[5], TrackerStore.ACTIVE, street, Address.EMPTY));
        }

        // Customer, title, first name, last name, phone
        Object[][] contacts = {
                {0, 2, "Megan", "Fourie", "021 555 0102"}, {0, 1, "Sipho", "Dlamini", "021 555 0103"},
                {1, 1, "Pieter", "Venter", "011 555 0143"}, {2, 3, "Ayesha", "Patel", "031 555 0178"},
                {3, 1, "Kevin", "Mokoena", "011 555 0191"}, {3, 2, "Linda", "Jacobs", "011 555 0192"},
                {4, 5, "Naledi", "Khumalo", "041 555 0124"}, {5, 3, "Grace", "Williams", "051 555 0169"}};
        List<Integer> contactIds = new ArrayList<>();
        for (Object[] c : contacts) {
            contactIds.add(store.saveContact(new Contact(0, customer[(Integer) c[0]], (Integer) c[1], (String) c[2],
                    (String) c[3], (String) c[4], "", "", ((String) c[2]).toLowerCase(java.util.Locale.ROOT)
                    + "@customer" + ((Integer) c[0] + 1) + ".example", "", TrackerStore.ACTIVE, Address.EMPTY)));
        }

        // Days ago, hour, customer, contact, owner, logged by, category, priority, status, description, comments
        Object[][] calls = {
                {38, 9, 1, 2, alex, jordan, 1, 4, TrackerStore.CLOSED, "Label printer on the packing line jams every few labels.",
                        new String[] {"Talked Pieter through cleaning the print head.", "Still jamming. New roller sent by courier.",
                                "Roller fitted. Working again."}},
                {30, 14, 0, 0, priya, priya, 2, 3, TrackerStore.CLOSED, "Asked for a price for two more tills.",
                        new String[] {"Quote sent to Megan."}},
                {21, 10, 3, 4, tom, alex, 1, 5, TrackerStore.CLOSED, "Depot scanners can't reach the server.",
                        new String[] {"Switch in the depot had failed. Replaced it.", "All scanners back online."}},
                {14, 11, 4, 6, priya, jordan, 4, 3, TrackerStore.PENDING, "Wants a visit to plan the new reception computers.",
                        new String[] {"Visit booked for next week."}},
                {9, 8, 2, 3, tom, tom, 1, 4, TrackerStore.OPEN, "Stock program says the database is locked.",
                        new String[] {"Restarted the service. Watching it."}},
                {7, 15, 5, 7, alex, priya, 3, 3, TrackerStore.OPEN, "New guest house, asking about a booking system.",
                        new String[] {}},
                {5, 9, 1, 2, tom, alex, 5, 3, TrackerStore.OPEN, "Label printer jams again, as before.",
                        new String[] {"Same roller? Asked Pieter for the printer's serial number."}},
                {3, 13, 0, 1, alex, alex, 1, 2, TrackerStore.OPEN, "Back office PC is slow in the mornings.",
                        new String[] {}},
                {2, 10, 3, 5, priya, jordan, 1, 5, TrackerStore.URGENT, "Fuel cards not reading at the depot.",
                        new String[] {"Card reader firmware update needed.", "Supplier sending the update today."}},
                {1, 16, 4, 6, jordan, jordan, 6, 1, TrackerStore.OPEN, "Asked for a copy of last month's invoice.",
                        new String[] {}},
                {0, 9, 2, 3, tom, priya, 1, 3, TrackerStore.OPEN, "Receipt printer prints blank slips.",
                        new String[] {}},
                {0, 11, 5, 7, alex, alex, 2, 3, TrackerStore.PENDING, "Wants to know if we can host their website.",
                        new String[] {"Sent our hosting prices."}}};
        List<Integer> callIds = new ArrayList<>();
        for (Object[] c : calls) {
            LocalDateTime logged = today.minusDays((Integer) c[0]).atTime((Integer) c[1], 0);
            if (logged.isAfter(now)) {
                logged = now;
            }
            int contact = (Integer) c[3] < 0 ? 0 : contactIds.get((Integer) c[3]);
            int owner = (Integer) c[4];
            int loggedBy = (Integer) c[5];
            int id = store.logCall(new Call(0, logged, null, loggedBy, owner, (Integer) c[6], customer[(Integer) c[2]],
                    contact, (Integer) c[7], (Integer) c[8], (String) c[9], owner == loggedBy || (Integer) c[0] > 1));
            callIds.add(id);
            String[] comments = (String[]) c[10];
            for (int i = 0; i < comments.length; i++) {
                LocalDateTime time = logged.plusHours(2L * (i + 1));
                store.addComment(id, i % 2 == 0 ? owner : loggedBy, comments[i], time.isAfter(now) ? now : time);
            }
        }

        // Days ago, who, call (index or -1), customer (index, used when no call), start, finish, description, km in, km out
        Object[][] lines = {
                {38, alex, 0, -1, "09:30", "10:15", "Phoned Pieter about the label printer", null, null},
                {37, alex, 0, -1, "08:00", "11:30", "Visited Kestrel, fitted the new roller", 41200, 41262},
                {30, priya, 1, -1, "14:00", "14:45", "Prepared the quote for two tills", null, null},
                {21, tom, 2, -1, "10:00", "13:00", "Replaced the depot switch", 88010, 88044},
                {14, priya, 3, -1, "11:00", "11:20", "Booked the visit", null, null},
                {9, tom, 4, -1, "08:15", "09:00", "Restarted the stock service", null, null},
                {7, alex, -1, 5, "15:00", "16:00", "Talked through booking systems", null, null},
                {5, tom, 6, -1, "09:00", "09:30", "Asked for the printer's details", null, null},
                {3, alex, 7, -1, "13:00", "14:30", "Checked the back office PC's start-up programs", null, null},
                {2, priya, 8, -1, "10:00", "12:00", "Worked with the card reader's supplier", 15500, 15530},
                {1, jordan, 9, -1, "16:00", "16:10", "Sent last month's invoice", null, null},
                {1, alex, -1, -1, "08:00", "08:45", "Team meeting", null, null},
                {0, tom, 10, -1, "09:15", "10:00", "Looked at the receipt printer", null, null},
                {0, alex, 11, -1, "11:00", "11:30", "Sent hosting prices", null, null}};
        for (Object[] l : lines) {
            int call = (Integer) l[2] < 0 ? 0 : callIds.get((Integer) l[2]);
            int cust = (Integer) l[3] < 0 ? 0 : customer[(Integer) l[3]];
            store.addLine(new TimeLine(0, (Integer) l[1], today.minusDays((Integer) l[0]), LocalTime.parse((String) l[4]),
                    LocalTime.parse((String) l[5]), (String) l[6], (Integer) l[0] > 0, (Integer) l[7], (Integer) l[8], call, cust));
        }
    }
}
