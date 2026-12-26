# Tracker Two: a map of the old program

This map describes the Visual Basic 6 program **Tracker Two** and how **Tracker Three**, its Java rebuild as a DFramework App Deck, follows it. It is drawn from the private repository `dalixinc/tracker-two-vb6`, `main` at `80bd48d`, read without changing it.

The real records in the old databases and dumps were not copied, and are not described here. Only the lookups were read: statuses, categories, priorities, titles, access flags and access templates. So were the tables' columns and the saved queries' SQL.

## Where it starts

- **`Tracker2.vbg`** is the project group. It starts `Tracker2.vbp` (version 1.0.132) and includes `TrackerDB\TrackerDB.vbp`.
  - `TrackerDB.dll` holds `clsLogin`, `clsRS` (recordsets), `AccessControl` and `CRegSettings`.
- **`Sub Main`** (`Modules\modTracker.bas`) does the following, in order:
  1. Allows one copy of the program to run at a time.
  2. Reads its settings from the registry through `CRegSettings`.
  3. Shows the splash for about two seconds.
  4. Loads the `GlobalSettings` table.
  5. Shows **Login**, then the main window, **`frmMDI`**.
- **`frmMDI`** is the main window:
  - On the left is a vbAccelerator Outlook-style bar (`vbalListBar`).
  - On the right, each screen opens in the space beside the bar.
  - The status bar shows `Tracker2 V1.00.0132` and the user's name and login.
  - The title is *Tracker 2 - on : database*, and *TEST DATA* when the test database is chosen at login.
- **The database** is reached through `Modules\modConnector.bas`, using `gConnect`, `gDisConnect` and `gUpDateDB`.
  - A registry setting (`Settings\DAT`) chooses between Microsoft Access (Jet), SQL Server through OLE DB, ODBC, and MSDE.
  - The screens write their own SQL, joined together from strings, and run it through that one connection.

## The Outlook bar

`LoadMenu` in `Forms\frmMDI.frm` sets `flgAdmin = 1` before its `Select Case`, so only `Case 1` runs. Cases 2 to 6 build a bar from an earlier product: Add Request, 14 Day View, Job Cards, Schedule, History, Devices, Resources, System Tables, Settings and Stats. They open forms that aren't in this project, so they're left out.

Each item shows only if the user's access template has the flag next to it. The flag numbers are positions in the `AccessFlag` table, ordered by `AccessFlagAID`.

| Group | Item | Key | Opens | Needs flag |
|---|---|---|---|---|
| Logging | Log Call | `LOGCALL` | `frmLog` | 8 Log Calls |
| | Open Call | `OPENCALL` | `frmLogOpen`, through `frmReferenceOpener` | 9 Open Calls |
| | My Calls | `MYCALLS` | `frmMyCalls` | none |
| | Time Sheet | `TIMESHEET` | `frmTimeSheet` | none |
| Reports | Customers | `RPT_CUSTOMER_LIST` | `frmRptCustomerList` | 15 CustomerListReport |
| | Customer Groups | `RPT_CUSTOMER_LIST_GROUP` | `frmRptCustomerListGroup` | 24 CustomerListGroupReport |
| | Call Summary | `DAILYCALL` | `frmRptDailyCalls` | 14 DailyCallsReport |
| | Calls by Cust | `REFBYCUST` | `frmRptRefByCust` | 11 View RefsByCust Report |
| | Individual Call | `INDIVIDUALOLEDB` | `frmRptIndividual` (`Forms\frmRptIndividualCall.frm`) | 25 (see below) |
| | Call Analysis | `OUTSTANDING` | `frmRptOutstandingCallDetail` | 16 OutstandingCallsReport |
| | Time Sheet | `TIMESHEETREP` | `frmRptTimeSheetADO` | 17 TimeSheetReport |
| Admin (needs flag 12 Admin Bar) | Add User | `EMPLOYEE_ADD` | `frmAdminEmployeeDetail` | 19 View Employees |
| | User List | `EMPLOYEE_LIST` | `frmEmployeeList` | 19 View Employees |
| | Add Cust | `CUSTOMER` | `frmCustomerDetails` | 21 View Customers |
| | Customer List | `CUSTOMER_LIST` | `frmCustomerList` | 21 View Customers |
| | Add Contact | `CONTACT` | `frmContactDetails` | 20 View Contacts |
| | Contact List | `CONTACT_LIST` | `frmContactlist` | 20 View Contacts |
| | Edit | `EDIT_SELECT` | `frmEditSelect` | 20 View Contacts ("For now, I wont give it it's own flag") |
| | Edit Registry | `REGISTRY` | `frmRegistrySet`, a floating window | 2 Set System Parameters |

**Flag 25 isn't in the old data.** The check for Individual Call reads item 25 of a 24-flag collection. The live SQL Server database must have had a 25th flag, but `tracker2.mdb` doesn't. Tracker Three adds flag 25, *Individual Call Report*, and gives it to the templates that have the other call reports.

**Renamed bar items.** When the `ParameterisedNames` global setting is 1, the four customer and contact items take their names from the `FieldParameters` table. The setting isn't in the old data, so the names above are the ones it shows.

## Access control

**Access templates** in the old data:

| Template | Flags |
|---|---|
| 1 Super User | all 24 |
| 2 Administrator | 1, 3, 4, 5, 8–24 |
| 3 Team Leader | 1, 4, 5, 8, 9, 10, 12, 14–17, 19–22, 24 |
| 4 Worker | 1, 8, 9, 12, 14–17, 20, 21, 24 |
| 5 Peon | none |

`tracker2.mdb` also has a sixth template, *Customer Admin*, with flags 1, 3–9, 12, 18, 19 and 22. The brief names five templates, so Tracker Three keeps those five, and this one is listed here so it isn't lost.

**The 24 flags:**

| Flags | Names |
|---|---|
| 1–7 | Login, Set System Parameters, Edit Employees, Edit Contacts, Edit Customers, Delete Contacts, Delete Customers |
| 8–14 | Log Calls, Open Calls, View All Calls, View RefsByCust Report, Admin Bar, DeleteStuff, DailyCallsReport |
| 15–21 | CustomerListReport, OutstandingCallsReport, TimeSheetReport, Delete Employees, View Employees, View Contacts, View Customers |
| 22–24 | EditStuff, Set Access Control, CustomerListGroupReport |

**What the flags do beyond the bar:**
- 3, 4 and 5 allow editing employees, contacts and customers.
- 6, 7 and 18 unlock a record's status, so it can be set to Deleted.
- 10 shows the person chooser in My Calls and the call reports, so the user can see other people's calls.
- 13 allows deleting lookups in the Edit screens.
- 22 allows editing a call's details and its customer from the call screens.
- 23 unlocks a user's access level.

**Login** (`frmLogin`):
- It looks up an active `AccessControl` row by login name, and compares the typed password with the stored one as plain text.
- It doesn't check flag 1.
- It has **Change Password** (`frmChangePWD`) and a **Test DB?** box, which adds `Test` to the database name.

**Tracker Three** keeps the templates and flags, and hides bar items in the same way. It also checks the flag in each screen. It stores a PBKDF2 hash of each password, never the password, and checks the typed password against the hash.

## Screens

| Old form | What it does | In Tracker Three |
|---|---|---|
| `frmSplash` | The product name, version, the licence and activation key, and the company name and logo | A splash with the Image 7 Synthetics logo, the name and the version. There's no licence or activation key. |
| `frmLogin`, `frmChangePWD` | User name, password, Change Password, Test DB? | Login and Change Password, both against the hash. Test DB? is replaced by the database setting. |
| `frmLog` (Log a Call) | Tabs: **Initial** (the call), **Add Comment**, **Time Sheet** (lines for this call or customer), **Customer Details** (edit the customer), plus two tabs for the Accpick product | The call, its comments, its time sheet lines and its customer's details. The Accpick tabs are left out. |
| `frmReferenceOpener`, `frmLogOpen` (Open a Call) | Find a call by reference number, or by customer (open calls only, newest or oldest first), then step through the calls and edit them | The same, with Previous and Next. |
| `frmMyCalls` | A grid of calls: owned by or logged by, a person (with flag 10), open only, between two dates. Colours by priority and for unseen calls. Double-click opens the call. **Export to Excel**. | The same, without Excel. |
| `frmTimeSheet` | Time sheet lines: date, start, finish, duration, description, customer, kilometres in and out, completed. Add Line, Delete Line, Retrieve (by dates), Fetch (from a CSV file). | The same, without Fetch. Tracker Two hung lines without a call off a "time sheet call", chosen by the `TestDataTSCall` and `LiveDataTSCall` settings. Tracker Three lets a line have no call instead, so neither setting is needed. |
| `frmAdvancedSearch` | Find a customer by known-as name, registered name, phone, email, or a contact's name | Built into choosing a customer, which searches all of those. |
| `frmCallRefNotifier` | Tells you the new call's reference number | A message with the number. |
| `frmAdminEmployeeDetail`, `frmPasswordConfirm` | A user: name, title, user number, extension, cellphone, email, address, status, login name, password (typed twice), access level, enabled | The same. |
| `frmEmployeeList` | Users: number, title, names, extension, cellphone, email, login, access level | The same. |
| `frmCustomerDetails` | A customer: number, trading name, known as, registered name, DS name, phones, fax, email, VAT number, account number, group, industry, area, status, street and postal address | The same, without DS name. |
| `frmCustomerList` | Customers: number, trading name, known as, phone, group, industry, area, status. `ShowDeletedCustomers` decides whether deleted ones are shown. | The same. |
| `frmContactDetails`, `frmContactlist` | A contact (title, names, phones, email, customer, status), and the list of contacts | The same. |
| `frmEditSelect` and `frmEditArea`, `frmEditCategory`, `frmEditCountry`, `frmEditGroup`, `frmEditIndustry`, `frmEditProvince` | Edit the lookup lists. Deleting needs flag 13. | One Edit screen for all six lists. |
| `frmRegistrySet` (Tracker 2 Setup) | The registry settings: the database (server, database, username, password, trusted), the access key, data access type, company, email server, last access and colours | A Settings screen, saved with Java Preferences (see Settings below). |

**Not used by the live program:** `frmLogCall`, `frmCustomer`, `frmDisplay`, `frmCustConfirm`, `frmRptDebtorsAddress` and `frmRptRefByCustOLEDB` (both commented out of the bar), `frmRptOutstandingcallDetailADO`, `TestForms\frmTmpTS`, `frmMailReader` and `frmMailer` (mail, left for later). `frmWhichCustomer` is used only by the time sheet's CSV Fetch.

## Tables

From `Database\tracker2.sql` (MySQL style, with `AUTO_INCREMENT`) and `Database\tracker2.mdb`, whose tables and saved queries are newer than the `.sql` file.

| Table | What it holds | In Tracker Three |
|---|---|---|
| `Reference` | **The call**: logged and due dates, has due date, logged by, owner, category, customer, priority, contact, call status, initial description, been checked | `Reference` |
| `ReferenceComment` | A call's comments: time, added by, details | `ReferenceComment` |
| `Timesheet` | Job date, start, finish, duration, description, completed, kilometres in and out, call, customer, employee | `Timesheet`. The duration is worked out, not stored. |
| `Customer`, `Address` | Customers and their street and postal addresses | `Customer`, `Address` |
| `Contact` | A customer's contacts | `Contact` |
| `Employee` | Users' details | `Employee` |
| `AccessControl` | Login name, password (plain text), access level (template), employee, status | `AccessControl`, with `PasswordHash` in place of `Password` |
| `AccessTemplate`, `AccessFlag`, `AccessItem` | Templates, flags, and which template has which flag | The same |
| `CallStatus`, `Category`, `Priority`, `Status`, `Title` | Lookups: Open, Pending, Deleted, Urgent, Closed; the categories; Very Low to Critical; Active, Blocked, Deleted; Mr, Mrs and so on | The same, with these values |
| `Group` (`Group_` in the `.sql` file), `Industry`, `Area`, `Province`, `Country` | Lookups for customers and addresses | `CustomerGroup` (`Group` is a keyword in SQL), `Industry`, `Area`, `Province`, `Country` |
| `GlobalSettings` | 21 settings for the whole system, such as show deleted customers, priority colours, known-as first and editable comments | `GlobalSettings` |
| `FieldParameters` | Alternative names for the customer and contact menu items | Left out: the setting that uses it isn't in the data |
| `PostCode` | 15,072 postcodes, for filling in addresses automatically | Left for later |
| `AccpickAccount`, `AccpickDetails`, `AccpickInfo` | Details of the Accpick product: installs, accounts, modules | Left out, product-specific |
| `JobCard`, `Task` | From the earlier product, empty | Left out |
| `eMail` | Mail sent about a call | Left for later, with mail |
| `zaxx`, `zzerg`, `*Old`, `~TMPCLP*` | Scratch and backup tables | Left out |

**Saved queries** the screens use, rebuilt as SQL in the connector: `qGetUsersAccessFlags`, `qLoadReference`, `qLoadReferenceWithDescr`, `qGetComments`, `qCallReport`, `qTimeSheet`, `qCustomerList`, `qContactList`, `qGetCompanyContact` and `qContactSearch`. `qIndividual`, which the Individual Call report reads, isn't in `tracker2.mdb`. It lived on the SQL Server. Its fields are known from the report designer (below).

## Reports

The reports were Crystal Reports 8.5. Each report form builds SQL from its options, opens a recordset, and hands it to a Crystal designer (`Designers\*.Dsr`, whose layout is in the binary `*.dsx`), or to an `.rpt` file in `Reports`.

| Bar item | Form options | Designers (SQL Server and Access) | Data | Fields, from the designer |
|---|---|---|---|---|
| Customers | Status; customer numbers from and to; names from and to; postcodes from and to; Industry, Area and Group filter (`frmReportIAGFilter`); sort by number, customer, address 1, 2 or 3, postcode or telephone | `crpCustomerList`, `crpCustomerListAccess` | `Customer` joined with `Address` | Customer and address fields |
| Customer Groups | As Customers, and sort by industry, group, area or contact person | `crpCustomerListGroups`, `crpCustomerListGroupsAccess` | `qGetCompanyContact`, ordered by industry | Number, known as, industry, group, area, telephone, contact name |
| Call Summary | Owned by or logged by, and who; status; priority; This Day, Past Week, All Calls, or between two dates; sort by reference, owner, customer, description, logged by, priority or status | `crpDailyCallsBasic`, `crpDailyCallsBasicWithDate` | `qLoadReferenceWithDescr` | Reference, date logged, owner, customer, description, logged by, priority, call status |
| Calls by Cust | Customer; owned by or logged by, and who; status; priority; dates as above | `crpRefsByCustomer` (`crpRefsByCustomerOLEDB` and `crpRefsByCustomer_GBCust` too) | `qCallReport` | Reference, date logged, owner, logged by, contact, priority, status, description, and each comment's time, author and text |
| Individual Call | A reference number | `crpIndividualCallOLEDB`, and on Access `crpIndividCallOLEDBAccess`, **which is missing** (below) | `qIndividual`, ordered by comment time | Reference, customer, known as, contact, category, priority, status, owner, logged by, date logged, description, and each comment's time, author and text |
| Call Analysis | By owner, by customer, logged by, or by category; status; priority; This Day, One Week, Week to Date, One Month, Month to Date, All Calls, or two dates; sort as Call Summary, and by category | `crpOutstandingCallsByOwner`, `…ByCust`, `…LoggedBy`, `…ByCategory`, each with an `Access` twin | `qLoadReferenceWithDescr` | As Call Summary, with category |
| Time Sheet | By employee or by customer; dates as Call Analysis; sort by job date, employee, customer, start, finish, duration, description or kilometres | `crpTimeSheetByEmployee`, `crpTimeSheetByCustomer`, each with an `Access` twin | `qTimeSheet` | Job date, employee, customer, start, finish, duration (in minutes), description, completed, kilometres in and out, with a sum of the durations |

**The layouts can't be read from the source.**
- In a `.Dsr` file, the text part only points at its `.dsx`.
- In the `.dsx` and `.rpt` files, the sections, positions and text objects are stored in Crystal's own encoded streams.
- What can be read is the `Database (TLV)` stream: the data source and the fields each report used, listed above.

So Tracker Three's reports, made with **JasperReports**, have the original data, filters, sorting, groupings and totals. Each is laid out as a plain listing: a title, the options chosen, the columns, a group heading wherever the old report grouped, and page numbers. No layout is invented to stand in for Crystal's. When the layouts are known, from a printout or from the reports opened in Crystal, the `.jrxml` files can be changed to match.

**A designer is missing.** `Tracker2.vbp` points at `..\..\..\Program Files\Microsoft Visual Studio\VB98\crpIndividCallOLEDBAccess.Dsr`, which isn't in the repository. It's the Access version of Individual Call. The SQL Server version, `crpIndividualCallOLEDB`, is there, and so is the `.rpt` it came from (`Reports\IndividualCallOLEDBAccess.rpt`).

`Tracker2.vbp` also points at four files under `..\Tracker2Doc\`: `frmRptIndividualCall.frm`, `crpTimeSheetByEmployee.Dsr`, `crpIndividualCall.Dsr` and `crpIndividualCallOLEDB.Dsr`. Copies of each are in the repository, in `Forms` and `Designers`.

## Settings

The old program kept these in the registry, through `CRegSettings`, under the company and product names. Tracker Three keeps them with Java Preferences, `java.util.prefs.Preferences`, under `com/dframework/trackerthree`, so each system keeps them in its own way: the registry on Windows, property lists on macOS, files under `~/.java` on Linux.

| Registry | What it held | Preferences |
|---|---|---|
| `Database\DSNName`, `Catalog`, `UID`, `Trusted` | Where the database is, and how to log in to it | `Database/Type` (SQLite now), `Database/Location`, `Database/Server`, `Database/Catalog`, `Database/User`, `Database/Trusted` |
| `Database\PWD` | The database password, in plain text | **Not kept.** SQLite has none. A server database's password should be asked for, or kept in the system's keychain, when one is added. |
| `Settings\DAT` | Access, MSDE or another data access type | `Database/Type` |
| `Settings\CursorType`, `Settings\LockType` | ADO cursor and lock types | Not needed with JDBC |
| `Settings\Company`, `Settings\Access` | Licensed to, and the activation key | Not kept: there's no licence |
| `Settings\eMailServer`, `eMail\SERVER`, `eMail\ADDRESS` | Mail | Left for later, with mail |
| `LastAccess\Time`, `LastAccess\User` | When the program was last closed, and who last logged in | `LastAccess/Time`, `LastAccess/User` |
| `Colours\VeryLowPriority`, `LowPriority`, `HighPriority`, `CriticalPriority`, `UnseenCall` | My Calls' colours | `Colours/…`, the same names |
| `Colours\B…`, `F…`, `DB…`, `DF…`, `Init…`, `Due…` | Colours for the earlier product's screens | Left out |
| `NetlogPath\Path`, `Settings\WindowState` | Where the program is installed, and the window's state | DFramework remembers the window for itself |

## Logo and company name

The old program was by *Independent Systems*:
- The company name is in `Tracker2.vbp` (`VersionCompanyName`) and on the splash.
- The logos are `Images\Independent Sys Logo.jpg` and `Images\IndependentSysLogoFaded.jpg`.

Tracker Three uses neither:
- It shows the **Image 7 Synthetics** logo, from `dalixinc/image7-games`, `images/logos/image7-synthetics-logo-full.png`, on the splash and in **About Tracker Three**, which says it's built by Image 7 Synthetics.
- The other icons aren't redesigned yet. The Outlook bar uses DFramework's own icons for now.

## How Tracker Three is built

- **An App Deck of Cartridges.** Each of the 19 bar items is its own Cartridge, for Swing (`dframework-tracker`) and for JavaFX (`dframework-tracker-fx`), in the category *Tracker Three*. The bar is the App Deck file `tracker-three.json`, which keeps Tracker Two's three groups in their order.
- **Its own application.** `TrackerThreeApp` (Swing) and `TrackerThreeFx` (JavaFX) show the splash, then the login, then the App Deck. Their Cartridges aren't added to the demos' bars; the demos' **App Decks › Tracker Three** starts them in their own process.
- **In a browser too.** `dframework-tracker-web` is a server that keeps each browser's screens, the same pages, and serves the browser version in `web/tracker/`: the same splash, login, bar, screens, reports and About. Both demos start it with **Open in browser**, and it deploys on its own (`docs/tracker-three/WEB.md`). Tracker Two had no web version; this is new.
- **Room for more Cartridges.** A user with *Set System Parameters* gets **Tools › Meta Creator**, which opens the App Deck to add Cartridges and test-run it with `--applet file`. A Cartridge that isn't one of Tracker Three's screens is shown to everyone; Tracker Three's own screens follow the access flags.
- **One engine.** `dframework-tracker-core` holds everything but the drawing: the screens as toolkit-neutral pages, the access rules, the database, the reports and the settings. The Swing and JavaFX views each draw any page, so a screen is written once.
- **One connector.** All SQL is in `TrackerStore`, written to run on any SQL database, behind `TrackerConnector`. SQLite (`SqliteConnector`) is the only one so far; another database needs only its own connector and schema.
- **A sample database.** A new database is filled with made-up customers, contacts, calls and time sheets, and the lookups and access templates from Tracker Two. The sample users have no password until each chooses one at the first login.
- **Passwords.** Stored as PBKDF2 hashes, with a salt, and checked against the hash. At least 8 characters.
- **Reports.** JasperReports, from designs in `src/main/reports`, compiled at build time. Swing shows them in JasperReports' viewer, which prints and saves them in several formats. JavaFX shows their pages, with Print and Save as web page. There's no PDF export yet: the PDF library JasperReports 7 uses isn't on Maven Central.

**Not the demo's *Tracker 2* group.** The Swing demo already had a *Tracker 2* group (My Calls on a made-up call log, and placeholders for Log Call, Open Call and Time Sheet) and a *Classic Outlook Bar (Tracker 2)* look, from when DFramework's Outlook bar was first drawn after Tracker Two's. Tracker Three is separate: the demos start it from their *App Decks* group. Since 4.4.26 the old *Tracker 2* group is gone, as Tracker Three does its job; the look stays, as DFramework's own history.

## Left for later

- **The import programs:** `Import From CSV (Chris)`, `Import From Excel(Cradun)`, `Import From Text`, `InputFromTextFile(SQL)`, `DataMigrator`, `DataMigratorEnhanced`, `ODBCtoExcel` and `Access multiple Tables`. The time sheet's CSV **Fetch** is left out with them.
- **The updater:** `Updater`, `UpdaterNonActiveX` and `Launcher`.
- **The system tray:** `TrackerSysTray` and `SystrayTesting`.
- **The setup packages:** `Tracker Setup`, `Package`, `Package (2)` and `PackageOld`.
- **Mail through JMail:** `frmMailer`, `frmMailReader`, the `eMail` table, the call screens' mail buttons, and the `UseEmail` and `eMailServer` settings.
- **Excel export** from My Calls.
- **Automatic postcodes:** the `PostCode` table and `AutoPostCodeGen`.
- **Accpick:** the tabs and tables for the Accpick product.
- **The *Customer Admin* template**, in the old data but not in the brief.
