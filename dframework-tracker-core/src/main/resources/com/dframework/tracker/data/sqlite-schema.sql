-- Tracker Three's tables for SQLite, translated from Tracker Two's Database\tracker2.sql (written for MySQL) and the
-- newer tables and columns in tracker2.mdb. Ids are INTEGER PRIMARY KEY, which SQLite numbers by itself, in place of
-- AUTO_INCREMENT. Dates are text, such as '2026-12-26 09:30:00'. "Group" is a keyword in SQL, so the customers' groups
-- are in CustomerGroup (Group_ in tracker2.sql). Passwords are never stored: AccessControl keeps a PBKDF2 hash.

CREATE TABLE Status (StatusAID INTEGER PRIMARY KEY, Description TEXT NOT NULL);
CREATE TABLE CallStatus (CallStatusAID INTEGER PRIMARY KEY, Description TEXT NOT NULL);
CREATE TABLE Priority (PriorityAID INTEGER PRIMARY KEY, Description TEXT NOT NULL);
CREATE TABLE Title (TitleAID INTEGER PRIMARY KEY, Description TEXT NOT NULL);
CREATE TABLE Category (CategoryAID INTEGER PRIMARY KEY, Description TEXT NOT NULL);
CREATE TABLE Area (AreaAID INTEGER PRIMARY KEY, Description TEXT NOT NULL);
CREATE TABLE CustomerGroup (CustomerGroupAID INTEGER PRIMARY KEY, Description TEXT NOT NULL);
CREATE TABLE Industry (IndustryAID INTEGER PRIMARY KEY, Description TEXT NOT NULL);
CREATE TABLE Country (CountryAID INTEGER PRIMARY KEY, Description TEXT NOT NULL);
CREATE TABLE Province (ProvinceAID INTEGER PRIMARY KEY, Description TEXT NOT NULL);

CREATE TABLE Address (
    AddressAID INTEGER PRIMARY KEY,
    Address1 TEXT NOT NULL DEFAULT '',
    Address2 TEXT NOT NULL DEFAULT '',
    Address3 TEXT NOT NULL DEFAULT '',
    PostCode TEXT NOT NULL DEFAULT '',
    ProvinceAID INTEGER REFERENCES Province,
    CountryAID INTEGER REFERENCES Country
);

CREATE TABLE Customer (
    CustomerAID INTEGER PRIMARY KEY,
    TradingName TEXT NOT NULL,
    RegisteredName TEXT NOT NULL DEFAULT '',
    KnownAs TEXT NOT NULL DEFAULT '',
    Telephone1 TEXT NOT NULL DEFAULT '',
    Telephone2 TEXT NOT NULL DEFAULT '',
    Fax TEXT NOT NULL DEFAULT '',
    EMail TEXT NOT NULL DEFAULT '',
    VatNumber TEXT NOT NULL DEFAULT '',
    AccountNumber TEXT NOT NULL DEFAULT '',
    CustomerGroupAID INTEGER REFERENCES CustomerGroup,
    IndustryAID INTEGER REFERENCES Industry,
    AreaAID INTEGER REFERENCES Area,
    StatusAID INTEGER NOT NULL DEFAULT 1 REFERENCES Status,
    StreetAddressAID INTEGER REFERENCES Address,
    PostalAddressAID INTEGER REFERENCES Address
);

CREATE TABLE Contact (
    ContactAID INTEGER PRIMARY KEY,
    CustomerAID INTEGER NOT NULL REFERENCES Customer,
    TitleAID INTEGER REFERENCES Title,
    FirstName TEXT NOT NULL DEFAULT '',
    LastName TEXT NOT NULL,
    WorkPhone TEXT NOT NULL DEFAULT '',
    HomePhone TEXT NOT NULL DEFAULT '',
    CellPhone TEXT NOT NULL DEFAULT '',
    EMail TEXT NOT NULL DEFAULT '',
    AccountNumber TEXT NOT NULL DEFAULT '',
    StatusAID INTEGER NOT NULL DEFAULT 1 REFERENCES Status,
    AddressAID INTEGER REFERENCES Address
);

CREATE TABLE Employee (
    EmployeeAID INTEGER PRIMARY KEY,
    EmployeeNumber TEXT NOT NULL DEFAULT '',
    TitleAID INTEGER REFERENCES Title,
    FirstName TEXT NOT NULL,
    LastName TEXT NOT NULL,
    FriendlyName TEXT NOT NULL DEFAULT '',
    Extension TEXT NOT NULL DEFAULT '',
    CellPhone TEXT NOT NULL DEFAULT '',
    EMail TEXT NOT NULL DEFAULT '',
    StatusAID INTEGER NOT NULL DEFAULT 1 REFERENCES Status,
    AddressAID INTEGER REFERENCES Address
);

CREATE TABLE AccessTemplate (AccessTemplateAID INTEGER PRIMARY KEY, Description TEXT NOT NULL);
CREATE TABLE AccessFlag (AccessFlagAID INTEGER PRIMARY KEY, FlagName TEXT NOT NULL);
CREATE TABLE AccessItem (
    AccessTemplateAID INTEGER NOT NULL REFERENCES AccessTemplate,
    AccessFlagAID INTEGER NOT NULL REFERENCES AccessFlag,
    PRIMARY KEY (AccessTemplateAID, AccessFlagAID)
);

CREATE TABLE AccessControl (
    AccessControlAID INTEGER PRIMARY KEY,
    EmployeeAID INTEGER NOT NULL UNIQUE REFERENCES Employee,
    LoginName TEXT NOT NULL UNIQUE COLLATE NOCASE,
    PasswordHash TEXT,
    AccessTemplateAID INTEGER NOT NULL REFERENCES AccessTemplate,
    Enabled INTEGER NOT NULL DEFAULT 1,
    StatusAID INTEGER NOT NULL DEFAULT 1 REFERENCES Status
);

CREATE TABLE Reference (
    ReferenceAID INTEGER PRIMARY KEY,
    DateLogged TEXT NOT NULL,
    HasDueDate INTEGER NOT NULL DEFAULT 0,
    DueDate TEXT,
    LoggedByAID INTEGER NOT NULL REFERENCES Employee,
    OwnerAID INTEGER NOT NULL REFERENCES Employee,
    CategoryAID INTEGER NOT NULL REFERENCES Category,
    CustomerAID INTEGER NOT NULL REFERENCES Customer,
    ContactAID INTEGER REFERENCES Contact,
    PriorityAID INTEGER NOT NULL REFERENCES Priority,
    CallStatusAID INTEGER NOT NULL REFERENCES CallStatus,
    InitialDescription TEXT NOT NULL DEFAULT '',
    BeenChecked INTEGER NOT NULL DEFAULT 0
);

CREATE TABLE ReferenceComment (
    ReferenceCommentAID INTEGER PRIMARY KEY,
    ReferenceAID INTEGER NOT NULL REFERENCES Reference,
    CommentTime TEXT NOT NULL,
    AddedByAID INTEGER NOT NULL REFERENCES Employee,
    CommentDetails TEXT NOT NULL
);

CREATE TABLE Timesheet (
    TimesheetAID INTEGER PRIMARY KEY,
    EmployeeAID INTEGER NOT NULL REFERENCES Employee,
    JobDate TEXT NOT NULL,
    StartTime TEXT NOT NULL,
    FinishTime TEXT NOT NULL,
    Description TEXT NOT NULL DEFAULT '',
    Completed INTEGER NOT NULL DEFAULT 0,
    KmIn INTEGER,
    KmOut INTEGER,
    ReferenceAID INTEGER REFERENCES Reference,
    CustomerAID INTEGER REFERENCES Customer
);

CREATE TABLE GlobalSettings (SettingName TEXT PRIMARY KEY, SettingValue TEXT NOT NULL DEFAULT '', Description TEXT NOT NULL DEFAULT '');

CREATE INDEX ReferenceCustomer ON Reference (CustomerAID);
CREATE INDEX ReferenceOwner ON Reference (OwnerAID);
CREATE INDEX CommentReference ON ReferenceComment (ReferenceAID);
CREATE INDEX TimesheetEmployee ON Timesheet (EmployeeAID, JobDate);
