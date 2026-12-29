package com.dframework.tracker.data;

import com.dframework.tracker.AccessFlag;
import com.dframework.tracker.AccessTemplate;
import com.dframework.tracker.TrackerInfo;
import com.dframework.core.login.LoginException;
import com.dframework.core.login.OwnerSetting;
import com.dframework.core.login.Passwords;
import com.dframework.tracker.Session;
import java.io.IOException;
import java.io.InputStream;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Proxy;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

/**
 * Everything Tracker Three keeps, asked for in plain SQL with parameters through one {@link TrackerConnector}, so a
 * different database needs a new connector and no change here or in the screens.
 *
 * <p>Ids of 0 mean "none" both ways: a 0 is written as {@code NULL}, and a {@code NULL} is read as 0.
 */
public final class TrackerStore {

    /** Status ids, as Tracker Two's {@code Status} table has them. */
    public static final int ACTIVE = 1, BLOCKED = 2, DELETED = 3;
    /** Call status ids, as Tracker Two's {@code CallStatus} table has them. */
    public static final int OPEN = 1, PENDING = 2, CALL_DELETED = 3, URGENT = 4, CLOSED = 5;

    private static final String CALL_COLUMNS = """
            SELECT r.ReferenceAID, r.DateLogged, r.HasDueDate, r.DueDate, r.InitialDescription, r.BeenChecked,
                   r.CustomerAID, r.PriorityAID, r.CallStatusAID, r.CategoryAID, r.OwnerAID, r.LoggedByAID,
                   c.TradingName, c.KnownAs, c.Telephone1,
                   o.FirstName AS OwnerFirst, o.LastName AS OwnerLast,
                   l.FirstName AS LoggedFirst, l.LastName AS LoggedLast,
                   p.Description AS Priority, s.Description AS CallStatus, g.Description AS Category,
                   t.FirstName AS ContactFirst, t.LastName AS ContactLast
            FROM Reference r
            JOIN Customer c ON c.CustomerAID = r.CustomerAID
            JOIN Employee o ON o.EmployeeAID = r.OwnerAID
            JOIN Employee l ON l.EmployeeAID = r.LoggedByAID
            JOIN Priority p ON p.PriorityAID = r.PriorityAID
            JOIN CallStatus s ON s.CallStatusAID = r.CallStatusAID
            JOIN Category g ON g.CategoryAID = r.CategoryAID
            LEFT JOIN Contact t ON t.ContactAID = r.ContactAID
            """;

    private final TrackerConnector connector;
    private final Dialect dialect;

    public TrackerStore(TrackerConnector connector) {
        this.connector = Objects.requireNonNull(connector);
        this.dialect = connector.dialect();
    }

    public TrackerConnector connector() {
        return connector;
    }

    // ---------------------------------------------------------------- creating

    /**
     * Makes the tables, and fills the lookups, the access flags and templates, and the global settings. Nothing else:
     * {@link SampleData} adds the sample customers, users and calls, if that's what {@code more} is.
     *
     * <p>It's all one transaction. Saving each of the hundred or so records by itself made the first start wait for the disk
     * as often, which took half a minute on a slow one, and stopping it part-way left a database that was never finished.
     */
    public void create(Contents more) throws SQLException {
        try (Connection connection = connector.connect()) {
            connection.setAutoCommit(false);
            try {
                TrackerStore making = new TrackerStore(new OneConnection(connector, connection));
                making.tables();
                more.add(making);
                connection.commit();
            } catch (SQLException | RuntimeException e) {
                connection.rollback();
                throw e;
            }
        }
    }

    /** What a new database starts with. */
    @FunctionalInterface
    public interface Contents {
        void add(TrackerStore store) throws SQLException;
    }

    /** Gives the same connection each time, and leaves it open for whoever made it. */
    private record OneConnection(TrackerConnector of, Connection connection) implements TrackerConnector {

        @Override
        public Connection connect() {
            return (Connection) Proxy.newProxyInstance(Connection.class.getClassLoader(), new Class<?>[] {Connection.class}, (proxy, method, args) -> {
                if (method.getName().equals("close")) {
                    return null;
                }
                try {
                    return method.invoke(connection, args);
                } catch (InvocationTargetException e) {
                    throw e.getCause();
                }
            });
        }

        @Override
        public Dialect dialect() {
            return of.dialect();
        }

        @Override
        public String describe() {
            return of.describe();
        }

        @Override
        public boolean isNew() throws SQLException {
            return of.isNew();
        }
    }

    private void tables() throws SQLException {
        String script;
        try (InputStream in = TrackerStore.class.getResourceAsStream(dialect.schemaResource())) {
            if (in == null) {
                throw new SQLException("No schema for " + dialect.name());
            }
            script = new String(in.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new SQLException("Can't read the schema: " + e.getMessage(), e);
        }
        try (Connection connection = connector.connect(); Statement statement = connection.createStatement()) {
            StringBuilder sql = new StringBuilder();
            for (String line : script.split("\n")) {
                if (line.strip().startsWith("--")) {
                    continue;
                }
                sql.append(line).append('\n');
                if (line.strip().endsWith(";")) {
                    statement.execute(sql.toString());
                    sql.setLength(0);
                }
            }
        }
        fill(Lookup.STATUS, "Active", "Blocked", "Deleted");
        fill(Lookup.CALL_STATUS, "Open", "Pending", "Deleted", "Urgent", "Closed");
        fill(Lookup.PRIORITY, "Very Low", "Low", "Normal", "High", "Critical");
        fill(Lookup.TITLE, "Mr", "Mrs", "Ms", "Miss", "Dr", "Prof");
        fill(Lookup.CATEGORY, "Support Call", "Enquiry", "Prospective Client", "Appointment", "Repeat Call", "General");
        for (AccessFlag flag : AccessFlag.values()) {
            update("INSERT INTO AccessFlag (AccessFlagAID, FlagName) VALUES (?, ?)", flag.id(), flag.flagName());
        }
        for (AccessTemplate template : AccessTemplate.values()) {
            update("INSERT INTO AccessTemplate (AccessTemplateAID, Description) VALUES (?, ?)", template.id(),
                    template.description());
            for (AccessFlag flag : template.flags()) {
                update("INSERT INTO AccessItem (AccessTemplateAID, AccessFlagAID) VALUES (?, ?)", template.id(), flag.id());
            }
        }
        for (GlobalSetting setting : GlobalSetting.values()) {
            update("INSERT INTO GlobalSettings (SettingName, SettingValue, Description) VALUES (?, ?, ?)",
                    setting.key(), setting.byDefault(), setting.description());
        }
    }

    private void fill(Lookup lookup, String... descriptions) throws SQLException {
        for (String description : descriptions) {
            addLookup(lookup, description);
        }
    }

    // ---------------------------------------------------------------- lookups

    /** A lookup's entries, in id order. */
    public List<Choice> choices(Lookup lookup) throws SQLException {
        return query("SELECT " + lookup.idColumn() + " AS Id, Description FROM " + lookup.table() + " ORDER BY "
                + lookup.idColumn(), row -> new Choice(row.getInt("Id"), row.getString("Description")));
    }

    public int addLookup(Lookup lookup, String description) throws SQLException {
        return insert("INSERT INTO " + lookup.table() + " (Description) VALUES (?)", description.strip());
    }

    public void renameLookup(Lookup lookup, int id, String description) throws SQLException {
        update("UPDATE " + lookup.table() + " SET Description = ? WHERE " + lookup.idColumn() + " = ?",
                description.strip(), id);
    }

    /** How many records use this entry, so it can't be deleted while any do. */
    public int uses(Lookup lookup, int id) throws SQLException {
        String[] where = switch (lookup) {
            case PROVINCE -> new String[] {"Address", "ProvinceAID"};
            case COUNTRY -> new String[] {"Address", "CountryAID"};
            case INDUSTRY -> new String[] {"Customer", "IndustryAID"};
            case GROUP -> new String[] {"Customer", "CustomerGroupAID"};
            case AREA -> new String[] {"Customer", "AreaAID"};
            case CATEGORY -> new String[] {"Reference", "CategoryAID"};
            default -> null;
        };
        if (where == null) {
            return Integer.MAX_VALUE;
        }
        return count("SELECT COUNT(*) FROM " + where[0] + " WHERE " + where[1] + " = ?", id);
    }

    /** Deletes an entry nothing uses. */
    public void deleteLookup(Lookup lookup, int id) throws SQLException {
        if (!lookup.editable() || uses(lookup, id) > 0) {
            throw new SQLException("It's still in use, so it can't be deleted.");
        }
        update("DELETE FROM " + lookup.table() + " WHERE " + lookup.idColumn() + " = ?", id);
    }

    // ---------------------------------------------------------------- settings for everyone

    /** The global settings, by name. */
    public Map<String, String> globalSettings() throws SQLException {
        Map<String, String> settings = new LinkedHashMap<>();
        for (Object[] pair : query("SELECT SettingName, SettingValue FROM GlobalSettings ORDER BY SettingName",
                row -> new Object[] {row.getString(1), row.getString(2)})) {
            settings.put((String) pair[0], (String) pair[1]);
        }
        return settings;
    }

    public boolean globalFlag(GlobalSetting setting) throws SQLException {
        return "1".equals(globalSettings().getOrDefault(setting.key(), setting.byDefault()));
    }

    public void setGlobal(GlobalSetting setting, String value) throws SQLException {
        if (update("UPDATE GlobalSettings SET SettingValue = ? WHERE SettingName = ?", value, setting.key()) == 0) {
            update("INSERT INTO GlobalSettings (SettingName, SettingValue, Description) VALUES (?, ?, ?)",
                    setting.key(), value, setting.description());
        }
    }

    // ---------------------------------------------------------------- logging in

    /** What's said for a wrong name or password, without saying which. */
    public static final String REFUSED = "That user name and password don't match.";

    /**
     * Logs in. The login must be active and enabled, and its template must have {@link AccessFlag#LOGIN}; the
     * password is checked against its hash.
     */
    public LoginResult login(String loginName, char[] password) throws SQLException {
        List<Object[]> found = query("""
                SELECT a.AccessControlAID, a.EmployeeAID, a.LoginName, a.PasswordHash, a.Enabled, a.StatusAID,
                       a.AccessTemplateAID, t.Description AS Template, e.FirstName, e.LastName, e.StatusAID AS EmployeeStatus
                FROM AccessControl a
                JOIN AccessTemplate t ON t.AccessTemplateAID = a.AccessTemplateAID
                JOIN Employee e ON e.EmployeeAID = a.EmployeeAID
                WHERE a.LoginName = ?""", row -> new Object[] {row.getInt("AccessControlAID"), row.getInt("EmployeeAID"),
                row.getString("LoginName"), row.getString("PasswordHash"), row.getInt("Enabled") == 1,
                row.getInt("StatusAID"), row.getInt("AccessTemplateAID"), row.getString("Template"),
                (row.getString("FirstName") + " " + row.getString("LastName")).trim(), row.getInt("EmployeeStatus")},
                loginName.strip());
        if (found.isEmpty()) {
            Passwords.matchNobody(password);
            return new LoginResult.Refused(REFUSED);
        }
        Object[] login = found.get(0);
        String hash = (String) login[3];
        if (hash == null) {
            return new LoginResult.NeedsPassword((Integer) login[0], (String) login[2]);
        }
        if (!Passwords.matches(password, hash)) {
            return new LoginResult.Refused(REFUSED);
        }
        Set<AccessFlag> flags = flagsOf((Integer) login[6]);
        if (!(Boolean) login[4] || (Integer) login[5] != ACTIVE || (Integer) login[9] != ACTIVE
                || !flags.contains(AccessFlag.LOGIN)) {
            return new LoginResult.Refused("This login isn't allowed in. Ask an administrator.");
        }
        return new LoginResult.In(new Session((Integer) login[0], (Integer) login[1], (String) login[2],
                (String) login[8], (String) login[7], flags));
    }

    /** Whether someone who logged in may stay: they haven't been turned off since. */
    public boolean mayStay(int accessControlId) throws SQLException {
        return allowed("a.AccessControlAID = ?", accessControlId).stream().findFirst().map(Allowed::may).orElse(false);
    }

    /** A login, and whether it may log in and give others their passwords. */
    private record Allowed(int id, String name, boolean hasPassword, boolean may, boolean runsIt) {
    }

    private List<Allowed> allowed(String which, Object... values) throws SQLException {
        List<Object[]> found = query("""
                SELECT a.AccessControlAID, a.LoginName, a.PasswordHash, a.Enabled, a.StatusAID, a.AccessTemplateAID,
                       e.StatusAID AS EmployeeStatus
                FROM AccessControl a JOIN Employee e ON e.EmployeeAID = a.EmployeeAID
                WHERE\s""" + which + " ORDER BY a.AccessControlAID", row -> new Object[] {row.getInt(1), row.getString(2),
                row.getString(3) != null, row.getInt(4) == 1 && row.getInt(5) == ACTIVE && row.getInt(7) == ACTIVE, row.getInt(6)},
                values);
        List<Allowed> all = new ArrayList<>();
        for (Object[] each : found) {
            Set<AccessFlag> flags = flagsOf((Integer) each[4]);
            boolean may = (Boolean) each[3] && flags.contains(AccessFlag.LOGIN);
            all.add(new Allowed((Integer) each[0], (String) each[1], (Boolean) each[2], may, may
                    && flags.containsAll(Set.of(AccessFlag.EDIT_EMPLOYEES, AccessFlag.SET_ACCESS_CONTROL))));
        }
        return all;
    }

    /**
     * Before other computers can connect: someone who can give the others their passwords needs one first. It's in the
     * settings if none of them has one, as nobody may choose a first password from another computer.
     */
    public void readyForOthers(OwnerSetting setting) throws SQLException, LoginException {
        List<Allowed> owners = allowed("1 = 1").stream().filter(Allowed::runsIt).toList();
        if (owners.stream().anyMatch(Allowed::hasPassword)) {
            return;
        }
        char[] first = setting.passwordOrRefuse(TrackerInfo.NAME);
        Allowed owner = owners.stream().filter(each -> setting.name().map(each.name()::equalsIgnoreCase).orElse(true)).findFirst()
                .orElseThrow(() -> new LoginException(setting.name().map(name -> name + " isn't a login that can add users.")
                        .orElse("Nobody in this database can add users.")));
        setPassword(owner.id(), first);
    }

    /**
     * The same on a cloud host, where the settings always have the owner's name. While nobody who can add users has a password,
     * as in the sample, the first of them takes that name if no login has it.
     */
    public void readyForHosting(OwnerSetting setting) throws SQLException, LoginException {
        List<Allowed> all = allowed("1 = 1");
        List<Allowed> owners = all.stream().filter(Allowed::runsIt).toList();
        String name = setting.name().orElseThrow();
        if (!owners.isEmpty() && owners.stream().noneMatch(Allowed::hasPassword)
                && all.stream().noneMatch(each -> each.name().equalsIgnoreCase(name))) {
            update("UPDATE AccessControl SET LoginName = ? WHERE AccessControlAID = ?", name, owners.get(0).id());
        }
        readyForOthers(setting);
    }

    /** Sets a login's password, keeping only its hash. */
    public void setPassword(int accessControlId, char[] password) throws SQLException {
        update("UPDATE AccessControl SET PasswordHash = ? WHERE AccessControlAID = ?", Passwords.hash(password),
                accessControlId);
    }

    /** Whether a login's password is this one. */
    public boolean passwordIs(int accessControlId, char[] password) throws SQLException {
        List<String> hashes = query("SELECT PasswordHash FROM AccessControl WHERE AccessControlAID = ?",
                row -> row.getString(1), accessControlId);
        return !hashes.isEmpty() && Passwords.matches(password, hashes.get(0));
    }

    /** The flags a template has, from {@code AccessItem}. */
    public Set<AccessFlag> flagsOf(int templateId) throws SQLException {
        EnumSet<AccessFlag> flags = EnumSet.noneOf(AccessFlag.class);
        for (Integer id : query("SELECT AccessFlagAID FROM AccessItem WHERE AccessTemplateAID = ?", row -> row.getInt(1),
                templateId)) {
            AccessFlag.byId(id).ifPresent(flags::add);
        }
        return flags;
    }

    public List<Choice> templates() throws SQLException {
        return query("SELECT AccessTemplateAID, Description FROM AccessTemplate ORDER BY AccessTemplateAID",
                row -> new Choice(row.getInt(1), row.getString(2)));
    }

    // ---------------------------------------------------------------- users

    /** Users who aren't deleted, by name, to choose from. */
    public List<Choice> people() throws SQLException {
        return query("SELECT EmployeeAID, FirstName, LastName FROM Employee WHERE StatusAID <> ? ORDER BY FirstName, LastName",
                row -> new Choice(row.getInt(1), (row.getString(2) + " " + row.getString(3)).trim()), DELETED);
    }

    public Optional<User> user(int id) throws SQLException {
        List<User> users = query("""
                SELECT e.*, a.LoginName, a.AccessTemplateAID, a.Enabled
                FROM Employee e LEFT JOIN AccessControl a ON a.EmployeeAID = e.EmployeeAID
                WHERE e.EmployeeAID = ?""", row -> new User(row.getInt("EmployeeAID"), row.getString("EmployeeNumber"),
                row.getInt("TitleAID"), row.getString("FirstName"), row.getString("LastName"),
                row.getString("FriendlyName"), row.getString("Extension"), row.getString("CellPhone"),
                row.getString("EMail"), row.getInt("StatusAID"), Address.EMPTY.withId(row.getInt("AddressAID")),
                Objects.requireNonNullElse(row.getString("LoginName"), ""), row.getInt("AccessTemplateAID"),
                row.getInt("Enabled") == 1), id);
        if (users.isEmpty()) {
            return Optional.empty();
        }
        User user = users.get(0);
        return Optional.of(new User(user.id(), user.number(), user.titleId(), user.firstName(), user.lastName(),
                user.friendlyName(), user.extension(), user.cellPhone(), user.email(), user.statusId(),
                address(user.address().id()), user.loginName(), user.templateId(), user.enabled()));
    }

    /** The login id of a user, or 0 if they have no login. */
    public int loginOf(int employeeId) throws SQLException {
        List<Integer> ids = query("SELECT AccessControlAID FROM AccessControl WHERE EmployeeAID = ?", row -> row.getInt(1),
                employeeId);
        return ids.isEmpty() ? 0 : ids.get(0);
    }

    /**
     * Adds or changes a user and their login. A new password, if given, replaces the old one; a new login without
     * one has no password, and is asked to choose one the first time it's used.
     *
     * @return the user's id
     */
    public int saveUser(User user, char[] newPassword) throws SQLException {
        Optional<Integer> other = query("SELECT EmployeeAID FROM AccessControl WHERE LoginName = ?", row -> row.getInt(1),
                user.loginName().strip()).stream().filter(id -> id != user.id()).findFirst();
        if (other.isPresent()) {
            throw new SQLException("Someone else already logs in as " + user.loginName().strip() + ".");
        }
        int addressId = saveAddress(user.address());
        int id = user.id();
        if (id == 0) {
            id = insert("""
                    INSERT INTO Employee (EmployeeNumber, TitleAID, FirstName, LastName, FriendlyName, Extension, CellPhone,
                                          EMail, StatusAID, AddressAID) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)""",
                    user.number(), ref(user.titleId()), user.firstName(), user.lastName(), user.friendlyName(),
                    user.extension(), user.cellPhone(), user.email(), user.statusId(), ref(addressId));
        } else {
            update("""
                    UPDATE Employee SET EmployeeNumber = ?, TitleAID = ?, FirstName = ?, LastName = ?, FriendlyName = ?,
                           Extension = ?, CellPhone = ?, EMail = ?, StatusAID = ?, AddressAID = ? WHERE EmployeeAID = ?""",
                    user.number(), ref(user.titleId()), user.firstName(), user.lastName(), user.friendlyName(),
                    user.extension(), user.cellPhone(), user.email(), user.statusId(), ref(addressId), id);
        }
        if (!user.loginName().isBlank()) {
            int login = loginOf(id);
            if (login == 0) {
                login = insert("""
                        INSERT INTO AccessControl (EmployeeAID, LoginName, AccessTemplateAID, Enabled, StatusAID)
                        VALUES (?, ?, ?, ?, ?)""", id, user.loginName().strip(), user.templateId(), user.enabled() ? 1 : 0,
                        user.statusId());
            } else {
                update("""
                        UPDATE AccessControl SET LoginName = ?, AccessTemplateAID = ?, Enabled = ?, StatusAID = ?
                        WHERE AccessControlAID = ?""", user.loginName().strip(), user.templateId(), user.enabled() ? 1 : 0,
                        user.statusId(), login);
            }
            if (newPassword != null && newPassword.length > 0) {
                setPassword(login, newPassword);
            }
        }
        return id;
    }

    /** The User List's rows. */
    public List<Map<String, Object>> userRows(boolean showDeleted) throws SQLException {
        return rows("""
                SELECT e.EmployeeAID AS Id, e.EmployeeNumber AS Number, ti.Description AS Title, e.FirstName, e.LastName,
                       e.Extension, e.CellPhone, e.EMail, a.LoginName, t.Description AS AccessLevel, s.Description AS Status
                FROM Employee e
                LEFT JOIN Title ti ON ti.TitleAID = e.TitleAID
                LEFT JOIN AccessControl a ON a.EmployeeAID = e.EmployeeAID
                LEFT JOIN AccessTemplate t ON t.AccessTemplateAID = a.AccessTemplateAID
                JOIN Status s ON s.StatusAID = e.StatusAID
                WHERE e.StatusAID <> ? OR ? = 1
                ORDER BY e.FirstName, e.LastName""", DELETED, showDeleted ? 1 : 0);
    }

    // ---------------------------------------------------------------- addresses

    public Address address(int id) throws SQLException {
        if (id == 0) {
            return Address.EMPTY;
        }
        List<Address> found = query("SELECT * FROM Address WHERE AddressAID = ?", row -> new Address(row.getInt("AddressAID"),
                row.getString("Address1"), row.getString("Address2"), row.getString("Address3"),
                row.getString("PostCode"), row.getInt("ProvinceAID"), row.getInt("CountryAID")), id);
        return found.isEmpty() ? Address.EMPTY : found.get(0);
    }

    /** Saves an address, and gives its id; a blank new one isn't saved, and is 0. */
    private int saveAddress(Address address) throws SQLException {
        if (address.id() == 0) {
            if (address.isBlank() && address.provinceId() == 0 && address.countryId() == 0) {
                return 0;
            }
            return insert("INSERT INTO Address (Address1, Address2, Address3, PostCode, ProvinceAID, CountryAID) "
                    + "VALUES (?, ?, ?, ?, ?, ?)", address.line1(), address.line2(), address.line3(), address.postCode(),
                    ref(address.provinceId()), ref(address.countryId()));
        }
        update("UPDATE Address SET Address1 = ?, Address2 = ?, Address3 = ?, PostCode = ?, ProvinceAID = ?, CountryAID = ? "
                + "WHERE AddressAID = ?", address.line1(), address.line2(), address.line3(), address.postCode(),
                ref(address.provinceId()), ref(address.countryId()), address.id());
        return address.id();
    }

    // ---------------------------------------------------------------- customers

    public Optional<Customer> customer(int id) throws SQLException {
        List<Customer> found = query("SELECT * FROM Customer WHERE CustomerAID = ?", row -> new Customer(
                row.getInt("CustomerAID"), row.getString("TradingName"), row.getString("RegisteredName"),
                row.getString("KnownAs"), row.getString("Telephone1"), row.getString("Telephone2"), row.getString("Fax"),
                row.getString("EMail"), row.getString("VatNumber"), row.getString("AccountNumber"),
                row.getInt("CustomerGroupAID"), row.getInt("IndustryAID"), row.getInt("AreaAID"), row.getInt("StatusAID"),
                Address.EMPTY.withId(row.getInt("StreetAddressAID")), Address.EMPTY.withId(row.getInt("PostalAddressAID"))),
                id);
        if (found.isEmpty()) {
            return Optional.empty();
        }
        Customer c = found.get(0);
        return Optional.of(new Customer(c.id(), c.tradingName(), c.registeredName(), c.knownAs(), c.telephone1(),
                c.telephone2(), c.fax(), c.email(), c.vatNumber(), c.accountNumber(), c.groupId(), c.industryId(),
                c.areaId(), c.statusId(), address(c.street().id()), address(c.postal().id())));
    }

    /** Adds or changes a customer, and gives its id. */
    public int saveCustomer(Customer c) throws SQLException {
        int street = saveAddress(c.street());
        int postal = saveAddress(c.postal());
        Object[] values = {c.tradingName(), c.registeredName(), c.knownAs(), c.telephone1(), c.telephone2(), c.fax(),
                c.email(), c.vatNumber(), c.accountNumber(), ref(c.groupId()), ref(c.industryId()), ref(c.areaId()),
                c.statusId(), ref(street), ref(postal)};
        if (c.id() == 0) {
            return insert("""
                    INSERT INTO Customer (TradingName, RegisteredName, KnownAs, Telephone1, Telephone2, Fax, EMail, VatNumber,
                           AccountNumber, CustomerGroupAID, IndustryAID, AreaAID, StatusAID, StreetAddressAID, PostalAddressAID)
                    VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)""", values);
        }
        Object[] withId = java.util.Arrays.copyOf(values, values.length + 1);
        withId[values.length] = c.id();
        update("""
                UPDATE Customer SET TradingName = ?, RegisteredName = ?, KnownAs = ?, Telephone1 = ?, Telephone2 = ?, Fax = ?,
                       EMail = ?, VatNumber = ?, AccountNumber = ?, CustomerGroupAID = ?, IndustryAID = ?, AreaAID = ?,
                       StatusAID = ?, StreetAddressAID = ?, PostalAddressAID = ?
                WHERE CustomerAID = ?""", withId);
        return c.id();
    }

    /** Customers to choose from: not deleted, and not blocked unless asked. */
    public List<Choice> customerChoices(boolean withBlocked) throws SQLException {
        return query("SELECT CustomerAID, TradingName, KnownAs FROM Customer WHERE StatusAID = ? OR (? = 1 AND StatusAID = ?) "
                + "ORDER BY CASE WHEN KnownAs = '' THEN TradingName ELSE KnownAs END",
                row -> new Choice(row.getInt(1), display(row.getString(2), row.getString(3))), ACTIVE, withBlocked ? 1 : 0,
                BLOCKED);
    }

    /**
     * Customers whose names, phone, email or contacts' names hold this text, as Tracker Two's Advanced Search found
     * them.
     */
    public List<Choice> findCustomers(String text) throws SQLException {
        String like = "%" + text.strip().toLowerCase(java.util.Locale.ROOT) + "%";
        return query("""
                SELECT DISTINCT c.CustomerAID, c.TradingName, c.KnownAs FROM Customer c
                LEFT JOIN Contact t ON t.CustomerAID = c.CustomerAID
                WHERE c.StatusAID <> ? AND (LOWER(c.TradingName) LIKE ? OR LOWER(c.KnownAs) LIKE ? OR LOWER(c.RegisteredName) LIKE ?
                   OR LOWER(c.Telephone1) LIKE ? OR LOWER(c.EMail) LIKE ? OR LOWER(t.FirstName) LIKE ? OR LOWER(t.LastName) LIKE ?)
                ORDER BY c.TradingName""", row -> new Choice(row.getInt(1), display(row.getString(2), row.getString(3))),
                DELETED, like, like, like, like, like, like, like);
    }

    /** The Customer List's rows. */
    public List<Map<String, Object>> customerRows(boolean showDeleted) throws SQLException {
        return rows("""
                SELECT c.CustomerAID AS Id, c.TradingName, c.KnownAs, c.Telephone1 AS Phone, g.Description AS CustomerGroup,
                       i.Description AS Industry, a.Description AS Area, s.Description AS Status
                FROM Customer c
                LEFT JOIN CustomerGroup g ON g.CustomerGroupAID = c.CustomerGroupAID
                LEFT JOIN Industry i ON i.IndustryAID = c.IndustryAID
                LEFT JOIN Area a ON a.AreaAID = c.AreaAID
                JOIN Status s ON s.StatusAID = c.StatusAID
                WHERE c.StatusAID <> ? OR ? = 1
                ORDER BY c.TradingName""", DELETED, showDeleted ? 1 : 0);
    }

    /** The Customers and Customer Groups reports' rows: every customer with its address, lookups and first contact. */
    public List<Map<String, Object>> customerReportRows(int statusId) throws SQLException {
        List<Map<String, Object>> customers = rows("""
                SELECT c.CustomerAID, c.TradingName, c.KnownAs, c.RegisteredName, c.Telephone1, c.Telephone2, c.Fax, c.EMail,
                       c.CustomerGroupAID, g.Description AS CustomerGroup, c.IndustryAID, i.Description AS Industry,
                       c.AreaAID, ar.Description AS Area, s.Description AS Status,
                       ad.Address1, ad.Address2, ad.Address3, ad.PostCode
                FROM Customer c
                LEFT JOIN CustomerGroup g ON g.CustomerGroupAID = c.CustomerGroupAID
                LEFT JOIN Industry i ON i.IndustryAID = c.IndustryAID
                LEFT JOIN Area ar ON ar.AreaAID = c.AreaAID
                LEFT JOIN Address ad ON ad.AddressAID = c.StreetAddressAID
                JOIN Status s ON s.StatusAID = c.StatusAID
                WHERE c.StatusAID = ? OR ? = 0""", statusId, statusId);
        // Each customer's first active contact, as qGetCompanyContact gave it.
        Map<Integer, String> firstContact = new java.util.HashMap<>();
        for (Object[] contact : query("SELECT CustomerAID, FirstName, LastName FROM Contact WHERE StatusAID = ? "
                + "ORDER BY ContactAID", row -> new Object[] {row.getInt(1), (row.getString(2) + " " + row.getString(3)).trim()},
                ACTIVE)) {
            firstContact.putIfAbsent((Integer) contact[0], (String) contact[1]);
        }
        for (Map<String, Object> customer : customers) {
            customer.put("ContactName", firstContact.getOrDefault((Integer) customer.get("CustomerAID"), ""));
        }
        return customers;
    }

    // ---------------------------------------------------------------- contacts

    public Optional<Contact> contact(int id) throws SQLException {
        List<Contact> found = query("SELECT * FROM Contact WHERE ContactAID = ?", row -> new Contact(row.getInt("ContactAID"),
                row.getInt("CustomerAID"), row.getInt("TitleAID"), row.getString("FirstName"), row.getString("LastName"),
                row.getString("WorkPhone"), row.getString("HomePhone"), row.getString("CellPhone"), row.getString("EMail"),
                row.getString("AccountNumber"), row.getInt("StatusAID"), Address.EMPTY.withId(row.getInt("AddressAID"))), id);
        if (found.isEmpty()) {
            return Optional.empty();
        }
        Contact c = found.get(0);
        return Optional.of(new Contact(c.id(), c.customerId(), c.titleId(), c.firstName(), c.lastName(), c.workPhone(),
                c.homePhone(), c.cellPhone(), c.email(), c.accountNumber(), c.statusId(), address(c.address().id())));
    }

    /** Adds or changes a contact, and gives its id. */
    public int saveContact(Contact c) throws SQLException {
        int address = saveAddress(c.address());
        if (c.id() == 0) {
            return insert("""
                    INSERT INTO Contact (CustomerAID, TitleAID, FirstName, LastName, WorkPhone, HomePhone, CellPhone, EMail,
                           AccountNumber, StatusAID, AddressAID) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)""",
                    c.customerId(), ref(c.titleId()), c.firstName(), c.lastName(), c.workPhone(), c.homePhone(),
                    c.cellPhone(), c.email(), c.accountNumber(), c.statusId(), ref(address));
        }
        update("""
                UPDATE Contact SET CustomerAID = ?, TitleAID = ?, FirstName = ?, LastName = ?, WorkPhone = ?, HomePhone = ?,
                       CellPhone = ?, EMail = ?, AccountNumber = ?, StatusAID = ?, AddressAID = ? WHERE ContactAID = ?""",
                c.customerId(), ref(c.titleId()), c.firstName(), c.lastName(), c.workPhone(), c.homePhone(), c.cellPhone(),
                c.email(), c.accountNumber(), c.statusId(), ref(address), c.id());
        return c.id();
    }

    /** A customer's active contacts, to choose from. */
    public List<Choice> contactsOf(int customerId) throws SQLException {
        return query("SELECT ContactAID, FirstName, LastName FROM Contact WHERE CustomerAID = ? AND StatusAID = ? "
                + "ORDER BY FirstName, LastName", row -> new Choice(row.getInt(1),
                (row.getString(2) + " " + row.getString(3)).trim()), customerId, ACTIVE);
    }

    /** The Contact List's rows. */
    public List<Map<String, Object>> contactRows(boolean showDeleted) throws SQLException {
        return rows("""
                SELECT t.ContactAID AS Id, ti.Description AS Title, t.FirstName, t.LastName, c.TradingName AS Customer,
                       t.WorkPhone AS Phone, t.CellPhone, t.EMail, s.Description AS Status
                FROM Contact t
                JOIN Customer c ON c.CustomerAID = t.CustomerAID
                LEFT JOIN Title ti ON ti.TitleAID = t.TitleAID
                JOIN Status s ON s.StatusAID = t.StatusAID
                WHERE t.StatusAID <> ? OR ? = 1
                ORDER BY t.LastName, t.FirstName""", DELETED, showDeleted ? 1 : 0);
    }

    // ---------------------------------------------------------------- calls

    public Optional<Call> call(int id) throws SQLException {
        List<Call> found = query("SELECT * FROM Reference WHERE ReferenceAID = ?", row -> new Call(row.getInt("ReferenceAID"),
                dialect.getDateTime(row, "DateLogged"), row.getInt("HasDueDate") == 1 ? dialect.getDateTime(row, "DueDate") : null,
                row.getInt("LoggedByAID"), row.getInt("OwnerAID"), row.getInt("CategoryAID"), row.getInt("CustomerAID"),
                row.getInt("ContactAID"), row.getInt("PriorityAID"), row.getInt("CallStatusAID"),
                row.getString("InitialDescription"), row.getInt("BeenChecked") == 1), id);
        return found.stream().findFirst();
    }

    /** Logs a new call, and gives its reference number. */
    public int logCall(Call call) throws SQLException {
        return insert("""
                INSERT INTO Reference (DateLogged, HasDueDate, DueDate, LoggedByAID, OwnerAID, CategoryAID, CustomerAID,
                       ContactAID, PriorityAID, CallStatusAID, InitialDescription, BeenChecked)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)""", call.logged(), call.hasDue() ? 1 : 0, call.due(),
                call.loggedById(), call.ownerId(), call.categoryId(), call.customerId(), ref(call.contactId()),
                call.priorityId(), call.statusId(), call.description(), call.checked() ? 1 : 0);
    }

    /** Changes a call. When someone other than its owner changes it, the owner hasn't seen it. */
    public void updateCall(Call call) throws SQLException {
        update("""
                UPDATE Reference SET HasDueDate = ?, DueDate = ?, OwnerAID = ?, CategoryAID = ?, CustomerAID = ?, ContactAID = ?,
                       PriorityAID = ?, CallStatusAID = ?, InitialDescription = ?, BeenChecked = ?
                WHERE ReferenceAID = ?""", call.hasDue() ? 1 : 0, call.due(), call.ownerId(), call.categoryId(),
                call.customerId(), ref(call.contactId()), call.priorityId(), call.statusId(), call.description(),
                call.checked() ? 1 : 0, call.id());
    }

    /** Notes whether a call's owner has seen it as it is now. */
    public void setChecked(int callId, boolean checked) throws SQLException {
        update("UPDATE Reference SET BeenChecked = ? WHERE ReferenceAID = ?", checked ? 1 : 0, callId);
    }

    public List<Comment> comments(int callId) throws SQLException {
        return query("""
                SELECT m.*, e.FirstName, e.LastName FROM ReferenceComment m JOIN Employee e ON e.EmployeeAID = m.AddedByAID
                WHERE m.ReferenceAID = ? ORDER BY m.CommentTime, m.ReferenceCommentAID""", row -> new Comment(
                row.getInt("ReferenceCommentAID"), row.getInt("ReferenceAID"), dialect.getDateTime(row, "CommentTime"),
                row.getInt("AddedByAID"), (row.getString("FirstName") + " " + row.getString("LastName")).trim(),
                row.getString("CommentDetails")), callId);
    }

    public int addComment(int callId, int addedById, String details, LocalDateTime time) throws SQLException {
        return insert("INSERT INTO ReferenceComment (ReferenceAID, CommentTime, AddedByAID, CommentDetails) VALUES (?, ?, ?, ?)",
                callId, time, addedById, details.strip());
    }

    /** A customer's calls' numbers, as Open Call steps through them. */
    public List<Integer> callsOf(int customerId, boolean openOnly, boolean newestFirst) throws SQLException {
        return query("SELECT ReferenceAID FROM Reference WHERE CustomerAID = ? AND (? = 0 OR CallStatusAID <> ?) ORDER BY "
                + "DateLogged " + (newestFirst ? "DESC" : "ASC") + ", ReferenceAID " + (newestFirst ? "DESC" : "ASC"),
                row -> row.getInt(1), customerId, openOnly ? 1 : 0, CLOSED);
    }

    /**
     * Calls with their customer, people and lookups by name, as {@code qLoadReferenceWithDescr} gave them, newest
     * first. Keys: ReferenceAID, DateLogged, DueDate, Customer, CustomerAID, Phone, Description, Owner, OwnerAID,
     * LoggedBy, Priority, PriorityAID, CallStatus, CallStatusAID, Category, ContactName, Checked.
     */
    public List<Map<String, Object>> callRows(CallFilter filter) throws SQLException {
        StringBuilder sql = new StringBuilder(CALL_COLUMNS).append(" WHERE 1 = 1");
        List<Object> params = new ArrayList<>();
        if (filter.personId() != 0) {
            sql.append(filter.ownedBy() ? " AND r.OwnerAID = ?" : " AND r.LoggedByAID = ?");
            params.add(filter.personId());
        }
        if (filter.openOnly()) {
            sql.append(" AND r.CallStatusAID <> ?");
            params.add(CLOSED);
        }
        if (filter.from() != null) {
            sql.append(" AND r.DateLogged >= ?");
            params.add(filter.from());
        }
        if (filter.to() != null) {
            sql.append(" AND r.DateLogged < ?");
            params.add(filter.to());
        }
        for (Object[] equal : new Object[][] {{"r.CallStatusAID", filter.statusId()}, {"r.PriorityAID", filter.priorityId()},
                {"r.CustomerAID", filter.customerId()}, {"r.CategoryAID", filter.categoryId()}}) {
            if ((Integer) equal[1] != 0) {
                sql.append(" AND ").append(equal[0]).append(" = ?");
                params.add(equal[1]);
            }
        }
        sql.append(" ORDER BY r.DateLogged DESC, r.ReferenceAID DESC");
        return query(sql.toString(), this::callRow, params.toArray());
    }

    private Map<String, Object> callRow(ResultSet row) throws SQLException {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("ReferenceAID", row.getInt("ReferenceAID"));
        map.put("DateLogged", dialect.getDateTime(row, "DateLogged"));
        map.put("DueDate", row.getInt("HasDueDate") == 1 ? dialect.getDateTime(row, "DueDate") : null);
        map.put("Customer", display(row.getString("TradingName"), row.getString("KnownAs")));
        map.put("CustomerAID", row.getInt("CustomerAID"));
        map.put("Phone", row.getString("Telephone1"));
        map.put("Description", row.getString("InitialDescription"));
        map.put("Owner", (row.getString("OwnerFirst") + " " + row.getString("OwnerLast")).trim());
        map.put("OwnerAID", row.getInt("OwnerAID"));
        map.put("LoggedBy", (row.getString("LoggedFirst") + " " + row.getString("LoggedLast")).trim());
        map.put("Priority", row.getString("Priority"));
        map.put("PriorityAID", row.getInt("PriorityAID"));
        map.put("CallStatus", row.getString("CallStatus"));
        map.put("CallStatusAID", row.getInt("CallStatusAID"));
        map.put("Category", row.getString("Category"));
        String contactLast = row.getString("ContactLast");
        map.put("ContactName", contactLast == null ? "" : (row.getString("ContactFirst") + " " + contactLast).trim());
        map.put("Checked", row.getInt("BeenChecked") == 1);
        return map;
    }

    // ---------------------------------------------------------------- time sheets

    /**
     * Time sheet lines, in date and time order. A 0 id or a {@code null} date means "any".
     */
    public List<TimeLine> lines(int employeeId, LocalDate from, LocalDate to, int callId, int customerId) throws SQLException {
        StringBuilder sql = new StringBuilder("SELECT * FROM Timesheet WHERE 1 = 1");
        List<Object> params = new ArrayList<>();
        for (Object[] equal : new Object[][] {{"EmployeeAID", employeeId}, {"ReferenceAID", callId},
                {"CustomerAID", customerId}}) {
            if ((Integer) equal[1] != 0) {
                sql.append(" AND ").append(equal[0]).append(" = ?");
                params.add(equal[1]);
            }
        }
        if (from != null) {
            sql.append(" AND JobDate >= ?");
            params.add(from);
        }
        if (to != null) {
            sql.append(" AND JobDate <= ?");
            params.add(to);
        }
        sql.append(" ORDER BY JobDate, StartTime, TimesheetAID");
        return query(sql.toString(), row -> new TimeLine(row.getInt("TimesheetAID"), row.getInt("EmployeeAID"),
                dialect.getDate(row, "JobDate"), dialect.getTime(row, "StartTime"), dialect.getTime(row, "FinishTime"),
                row.getString("Description"), row.getInt("Completed") == 1, integer(row, "KmIn"), integer(row, "KmOut"),
                row.getInt("ReferenceAID"), row.getInt("CustomerAID")), params.toArray());
    }

    /** Adds a line; a line on a call is for that call's customer. */
    public int addLine(TimeLine line) throws SQLException {
        int customer = line.customerId();
        if (customer == 0 && line.callId() != 0) {
            customer = call(line.callId()).map(Call::customerId).orElse(0);
        }
        return insert("""
                INSERT INTO Timesheet (EmployeeAID, JobDate, StartTime, FinishTime, Description, Completed, KmIn, KmOut,
                       ReferenceAID, CustomerAID) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)""", line.employeeId(), line.date(),
                line.start(), line.finish(), line.description(), line.completed() ? 1 : 0, line.kmIn(), line.kmOut(),
                ref(line.callId()), ref(customer));
    }

    public void deleteLine(int id) throws SQLException {
        update("DELETE FROM Timesheet WHERE TimesheetAID = ?", id);
    }

    /** Whose a line is, or 0 if there's no such line. */
    public int lineOwner(int id) throws SQLException {
        List<Integer> owners = query("SELECT EmployeeAID FROM Timesheet WHERE TimesheetAID = ?", row -> row.getInt(1), id);
        return owners.isEmpty() ? 0 : owners.get(0);
    }

    // ---------------------------------------------------------------- names

    /** A customer's name, or "" for none. */
    public String customerName(int id) throws SQLException {
        return customer(id).map(Customer::displayName).orElse("");
    }

    /** A user's whole name, or "" for none. */
    public String personName(int id) throws SQLException {
        List<String> names = query("SELECT FirstName, LastName FROM Employee WHERE EmployeeAID = ?",
                row -> (row.getString(1) + " " + row.getString(2)).trim(), id);
        return names.isEmpty() ? "" : names.get(0);
    }

    /** A lookup entry's description, or "" for none. */
    public String describe(Lookup lookup, int id) throws SQLException {
        return choices(lookup).stream().filter(choice -> choice.id() == id).map(Choice::text).findFirst().orElse("");
    }

    // ---------------------------------------------------------------- plumbing

    /** Reads one row into a value. */
    @FunctionalInterface
    public interface RowReader<T> {
        T read(ResultSet row) throws SQLException;
    }

    <T> List<T> query(String sql, RowReader<T> reader, Object... params) throws SQLException {
        try (Connection connection = connector.connect(); PreparedStatement statement = connection.prepareStatement(sql)) {
            bind(statement, params);
            try (ResultSet rows = statement.executeQuery()) {
                List<T> all = new ArrayList<>();
                while (rows.next()) {
                    all.add(reader.read(rows));
                }
                return all;
            }
        }
    }

    /** Rows as maps from column label to value, in column order. */
    List<Map<String, Object>> rows(String sql, Object... params) throws SQLException {
        return query(sql, row -> {
            Map<String, Object> map = new LinkedHashMap<>();
            for (int i = 1; i <= row.getMetaData().getColumnCount(); i++) {
                Object value = row.getObject(i);
                map.put(row.getMetaData().getColumnLabel(i), value instanceof Long l && l <= Integer.MAX_VALUE
                        && l >= Integer.MIN_VALUE ? Integer.valueOf(l.intValue()) : value == null ? "" : value);
            }
            return map;
        }, params);
    }

    int update(String sql, Object... params) throws SQLException {
        try (Connection connection = connector.connect(); PreparedStatement statement = connection.prepareStatement(sql)) {
            bind(statement, params);
            return statement.executeUpdate();
        }
    }

    int insert(String sql, Object... params) throws SQLException {
        try (Connection connection = connector.connect();
             PreparedStatement statement = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            bind(statement, params);
            statement.executeUpdate();
            try (ResultSet keys = statement.getGeneratedKeys()) {
                if (!keys.next()) {
                    throw new SQLException("The database gave no id for the new record.");
                }
                return keys.getInt(1);
            }
        }
    }

    private int count(String sql, Object... params) throws SQLException {
        return query(sql, row -> row.getInt(1), params).get(0);
    }

    private void bind(PreparedStatement statement, Object... params) throws SQLException {
        for (int i = 0; i < params.length; i++) {
            Object value = params[i];
            int index = i + 1;
            if (value instanceof LocalDateTime time) {
                dialect.setDateTime(statement, index, time);
            } else if (value instanceof LocalDate date) {
                dialect.setDate(statement, index, date);
            } else if (value instanceof LocalTime time) {
                dialect.setTime(statement, index, time);
            } else {
                statement.setObject(index, value);
            }
        }
    }

    /** 0 is no record, so {@code NULL}. */
    private static Integer ref(int id) {
        return id == 0 ? null : id;
    }

    private static Integer integer(ResultSet row, String column) throws SQLException {
        int value = row.getInt(column);
        return row.wasNull() ? null : value;
    }

    private static String display(String tradingName, String knownAs) {
        return knownAs == null || knownAs.isBlank() ? tradingName : knownAs;
    }
}
