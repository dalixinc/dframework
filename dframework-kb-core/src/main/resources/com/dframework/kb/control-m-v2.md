# Control-M: BMC's Workload Orchestration System (Version 2)

*Written by Una (Knowledge-base Custodian) for Dalix (Dale) Man and the Image 7 Synthetics team.*  
*Date: 24 December 2026.*  
*Document file: `/workspace/dframework-docs/knowledge-base/control-m-v2.md` (Version 2).*

This article is the third entry in the knowledge base being prepared for the DFramework Master Suite, sitting beside the Java history article (`java-history-1-to-27-v2.md`) and the security history article (`security-history-v1.md`). It is a deep dive into Control-M, the workload orchestration product from BMC Software: what it is, where it came from, the parts it is built from, how it schedules and links work, how operators watch that work, how workflows are written as code, where it is used, and how the self-hosted product differs from Control-M SaaS (Software as a Service, meaning the product is run for you by BMC).

Version 2 keeps Version 1 unchanged and adds three sections. Section 10 shows how to trigger work and get back whether it succeeded or failed. Section 11 shows how to fetch the job log and the job output that tell what went wrong. Section 12 covers Control-M Managed File Transfer (MFT), including SFTP (SSH File Transfer Protocol). The later sections of Version 1 are renumbered: "Where Control-M Is Used" is now Section 13, "Self-Hosted Control-M and Control-M SaaS" is now Section 14, and "Sources" is now Section 15.

The facts below were checked against BMC's own documentation on 24 December 2026: the Control-M documentation pages at `documents.bmc.com/supportu`, the BMC Documentation portal at `docs.bmc.com`, BMC's product support pages, and BMC product pages and datasheets. Where a historical claim comes from a source other than BMC, the text says so. The jobs-as-code examples in Section 9 follow BMC's documented syntax. They were not deployed to or run on a Control-M system, because none is installed on the shared computer; Section 9.6 explains exactly what was and was not checked. The new examples in Sections 10 to 12 were checked in the same way; Section 12.5 explains what was and was not checked for them.

As agreed for now, this version has no definition blocks and no extra-knowledge blocks.

---

## Contents

1. [What Control-M Is](#1-what-control-m-is)
2. [A Short History of Control-M](#2-a-short-history-of-control-m)
3. [The Main Parts and How They Fit Together](#3-the-main-parts-and-how-they-fit-together)
4. [Jobs](#4-jobs)
5. [Folders](#5-folders)
6. [Scheduling](#6-scheduling)
7. [Dependencies, Events, and Resources](#7-dependencies-events-and-resources)
8. [Monitoring](#8-monitoring)
9. [How Workflows Are Defined, Including Jobs as Code](#9-how-workflows-are-defined-including-jobs-as-code)
10. [Getting Results Back After Triggering Work](#10-getting-results-back-after-triggering-work)
11. [The Log and the Output: Finding Out What Went Wrong](#11-the-log-and-the-output-finding-out-what-went-wrong)
12. [Managed File Transfer, Including SFTP](#12-managed-file-transfer-including-sftp)
13. [Where Control-M Is Used](#13-where-control-m-is-used)
14. [Self-Hosted Control-M and Control-M SaaS](#14-self-hosted-control-m-and-control-m-saas)
15. [Sources](#15-sources)

---

## 1. What Control-M Is

Most organisations run a great deal of work that nobody starts by hand: overnight batch programs, file transfers between partners, database loads, reports, backups, and data pipelines that feed reporting systems. This work has to start at the right time, in the right order, on the right machine, and somebody has to know when it fails. Control-M is BMC's product for defining, scheduling, running, and watching that work from one place.

BMC's documentation describes Control-M as "a workload automation solution that enables you to schedule and execute business workflows across various platforms and applications from a single point of control". The same page defines the two ideas the whole product rests on:

- A **job** is "an execution unit, such as a script or command, that executes at the operating system level, or as part of a third-party business application".
- A **workflow** is "a series of visually connected jobs in Control-M that execute at specific times, in a specific sequence, and under specific conditions".

BMC's product page calls Control-M "workflow orchestration software". The older industry names for the same kind of product are "batch scheduling" and "workload automation". All three names describe the same job: deciding what runs, when it runs, what it waits for, and what happens afterwards.

A useful way to picture Control-M is as the conductor of an orchestra. The musicians (the scripts, programs, and cloud services) do the actual work. The conductor does not play an instrument, but decides when each section starts, makes sure the strings wait for the woodwind to finish, and notices at once if someone misses an entry.

```mermaid
flowchart TD
    DEF["Workflow definitions<br/>jobs, folders, schedules,<br/>dependencies, actions"]
    SCH["Scheduling engine<br/>Control-M/Server decides<br/>which jobs are due today"]
    WAIT["Prerequisite checks<br/>time window, events,<br/>resources, confirmation"]
    RUN["Execution<br/>Control-M/Agent or<br/>Remote Host runs the job"]
    POST["After the job ends<br/>record status and output,<br/>add or delete events,<br/>send notifications"]
    MON["Monitoring<br/>operators watch, hold,<br/>rerun, or fix jobs"]

    DEF --> SCH --> WAIT --> RUN --> POST
    POST -->|"events release<br/>successor jobs"| WAIT
    RUN --> MON
    POST --> MON
```

The rest of this article follows that picture: the parts that carry it out (Section 3), the definitions (Sections 4 and 5), the scheduling rules (Section 6), the dependencies (Section 7), the monitoring (Section 8), and the ways of writing the definitions (Section 9).

---

## 2. A Short History of Control-M

### 2.1 Origins on the Mainframe

Control-M began as a mainframe batch scheduler. A BMC white paper on automation describes BMC enhancing Control-M "over the years, evolving it from its origins as a mainframe batch scheduler to a distributed job scheduler and then to a workload automation solution".

A BMC history infographic, "A Brief History of BMC Control-M" (copyright BMC Software, 2012), places two early milestones:

- **1987:** "Control-M begins its life as a mainframe solution."
- **1991:** "Control-M becomes first enterprise-wide job scheduling solution."

The same infographic marks 2005 as the year an "agentless solution is now possible" and 2012 as the year "BMC Control-M 8 released". It does not name the company that first wrote Control-M.

### 2.2 New Dimension Software and the BMC Acquisition (1999)

Control-M was created by New Dimension Software, an Israeli company. BMC's tender offer filing with the United States Securities and Exchange Commission includes BMC's press release of 8 March 1999, announcing that BMC had "signed a Share Purchase and Tender Agreement to acquire New Dimension Software". The release describes New Dimension Software as "an industry leader in enterprise management, specializing in job scheduling, managing computer generated output and documents, and security and user administration", and notes that its worldwide headquarters were in Israel. BMC's annual report (Form 10-K) records the completion: "In April 1999, we acquired through a public tender offer in excess of 95% of the outstanding ordinary shares of New Dimension."

### 2.3 The Version 9 Line

BMC's product support pages list the release dates of Control-M/Server for UNIX and Microsoft Windows:

| Version | Release date (BMC support pages) | Support status on 24 December 2026 |
| --- | --- | --- |
| 9.0.00 | 15 July 2015 | End of version support |
| 9.0.19 | 4 March 2019 | End of version support |
| 9.0.20 | 24 July 2020 | End of version support |
| 9.0.21 | 8 September 2022 | Limited support |
| 9.0.22 | 19 May 2025 | Full support |
| 9.0.27 | 4 November 2026 | Full support |

Two points are worth noticing. First, the numbering jumps from 9.0.22 to 9.0.27. BMC's release notes page for 9.0.27 lists it as released in October 2026, while the support table gives 4 November 2026; both are BMC pages, and this article does not try to reconcile the small difference. Second, versions between 9.0.00 and 9.0.19 existed (for example, BMC documents a fix pack called 9.0.18.200), but they are no longer listed on the support page above, so their dates are not given here.

Some milestones inside the Version 9 line, taken from BMC release notes and documentation:

- **Jobs as code.** BMC's notes for fix pack 9.0.18.200 (published 4 October 2018) describe the Control-M Automation API (Application Programming Interface) continuing to evolve, with "extended Jobs-as-Code supportability over JSON notation". JSON (JavaScript Object Notation) is a plain-text format for structured data. So jobs as code was already part of Control-M by 2018; the notes do not say in which earlier release it first appeared.
- **Control-M SaaS.** BMC's documentation says "Control-M SaaS is generally available starting from December 1, 2020".
- **Version 9.0.21 (2022).** Added Control-M Workflow Insights, moved user and role management into Control-M Web, added the "Bridge" option for adjusting events (Section 7.4), and added the ability to define a z/OS job through the Automation API.
- **Version 9.0.22 (2025).** The Automation API command line became Python-based rather than Node.js-based, and Control-M Data Assurance was introduced as an add-on for checking data quality inside workflows.
- **Version 9.0.27 (2026).** The Control-M desktop client and the Control-M Configuration Manager "are no longer supported in version 9.0.27 and is now replaced by Control-M Web" (BMC's wording). The release adds Transport Layer Security (TLS) 1.3 between components, lets Control-M fetch secrets from CyberArk, HashiCorp Vault, and Azure Key Vault, and exposes job management through a built-in Model Context Protocol server so that outside assistants can trigger jobs, check workflow status, and investigate failures.

```mermaid
flowchart TD
    H1["1987<br/>Control-M begins as a mainframe solution<br/>(BMC history infographic)"]
    H2["1991<br/>Described by BMC as the first<br/>enterprise-wide job scheduling solution"]
    H3["1999<br/>BMC acquires New Dimension Software<br/>(announced 8 March, completed April)"]
    H4["2005<br/>Agentless hosts become possible<br/>(BMC history infographic)"]
    H5["2012<br/>Control-M 8 released"]
    H6["15 July 2015<br/>Control-M/Server 9.0.00"]
    H7["By October 2018<br/>Jobs as code through the Automation API<br/>(fix pack 9.0.18.200 notes)"]
    H8["24 July 2020<br/>Version 9.0.20"]
    H9["1 December 2020<br/>Control-M SaaS generally available"]
    H10["8 September 2022<br/>Version 9.0.21"]
    H11["19 May 2025<br/>Version 9.0.22"]
    H12["October or November 2026<br/>Version 9.0.27: Control-M Web replaces<br/>the desktop client"]

    H1 --> H2 --> H3 --> H4 --> H5 --> H6 --> H7 --> H8 --> H9 --> H10 --> H11 --> H12
```

---

## 3. The Main Parts and How They Fit Together

BMC's architecture documentation names three layers of components, plus plug-ins and add-ons:

| Component | BMC's description, in short |
| --- | --- |
| **Control-M/Enterprise Manager** | "Provides a central point of access and control for Control-M/Servers." It lets people "view, monitor, manage, and intervene in batch workflow processing across the entire enterprise". |
| **Control-M/Server** | "Schedules jobs, manages job processing workflows, and provides notifications of job workflow status." It is the scheduling engine, and it schedules jobs onto other computers that act as Control-M/Agents or Remote Hosts. |
| **Control-M/Agent and Remote Hosts** | "Run and track jobs according to the associated Control-M/Server." A computer can have an Agent installed, or it can be an agentless computer, known as a Remote Host. |
| **Plug-ins** | "Enable you to connect to external applications and run Control-M jobs." |
| **Control-M Add-Ons** | "Enable you to use Business Service Management features." |

```mermaid
flowchart TD
    WEB["Control-M Web, Automation API,<br/>and older desktop clients"]
    EM["Control-M/Enterprise Manager<br/>central point of control, with its database<br/>of definitions, active jobs, and events"]
    GCS["Global Conditions Server<br/>passes global events<br/>between Servers"]
    S1["Control-M/Server A<br/>scheduling engine"]
    S2["Control-M/Server B<br/>or Control-M for z/OS"]
    AG1["Control-M/Agents<br/>run and track jobs"]
    AG2["Control-M/Agents<br/>run and track jobs"]
    MF["Mainframe jobs"]
    RH["Remote Hosts<br/>no Agent installed, reached<br/>through an Agent over Secure Shell<br/>or Windows Management Instrumentation"]

    WEB --> EM
    EM --- GCS
    EM --> S1
    EM --> S2
    GCS -.-> S1
    GCS -.-> S2
    S1 --> AG1
    S2 --> AG2
    S2 --> MF
    AG1 --> RH
```

### 3.1 Control-M/Enterprise Manager

The Enterprise Manager is the single point of control above the scheduling servers. BMC says it lets users view the status of job schedules and execution, ask for more information, make changes to production, and handle problems. It also "passes global events among Control-M/Servers", which is how a job on one Server can wait for a job on another Server (Section 7.3).

BMC groups its parts into three kinds:

- **Clients**, the interfaces people use: Control-M Web for planning, monitoring and configuration; Control-M Self Service for business users; Control-M Workload Change Manager for requesting and standardising changes; Reports; command line utilities; and the Control-M Automation API, which "enables developers and DevOps engineers to build and deploy job workflows as code". The older desktop client and Configuration Manager are listed in the 9.0.21 documentation, but version 9.0.27 withdraws them in favour of Control-M Web.
- **Servers** inside the Enterprise Manager, such as the graphical interface server (which talks to each Control-M/Server through a gateway, one gateway per Server), the Global Conditions Server, the Configuration Manager Server, and the web server that serves Control-M Web and the Automation API.
- **Infrastructure**, including the Enterprise Manager database, which BMC describes as holding "Active Jobs folders (job processing definitions), resources, and events".

### 3.2 Control-M/Server

BMC calls Control-M/Server the heart of Control-M processing: "the scheduling engine that schedules jobs, manages job processing flows, performs load balancing, and handles requests from" the Enterprise Manager. Each Server keeps its own database, including the Active Jobs for the current day, and sends job-handling requests to the Agents and Remote Hosts under its control. One Server can control many hosts.

There is also **Control-M for z/OS**, the mainframe form of the scheduling server, which is defined and handled through the same Control-M clients.

### 3.3 Control-M/Agent

An Agent is installed on a computer that is to run jobs. BMC says Agents "submit jobs, perform requests from each Control-M/Server and perform post-processing analysis of completed jobs". The Agent handles requests to submit a job, to report on jobs that were submitted, are running, or have finished, to view or edit job scripts, to view job output or documentation, and to stop running jobs. Several Agents can be grouped into a **host group** so that Control-M can balance the processing load between them.

BMC also documents Agents for other platforms: Control-M/Agent for UNISYS 2200, for IBM i (AS/400), and for TANDEM Guardian.

### 3.4 Remote Hosts (Agentless Hosts)

A Remote Host is a computer that runs Control-M jobs without having an Agent installed. BMC's older client documentation says a Remote Host "runs all jobs assigned to its specific host ID and does not require version updates", and that Remote Hosts "are connected to and managed by a specific Control-M/Agent". The Agent reaches the Remote Host over Secure Shell (SSH) on UNIX, Windows, z/OS UNIX System Services and PASE on AS/400, or over Windows Management Instrumentation (WMI) on Windows.

The newer Control-M SaaS documentation uses the name **Agentless Host** for the same idea: hosts that "can execute, track, and analyze completed jobs even though Control-M/Agent is not installed". It adds that an Agentless Host "can concurrently execute up to 100 jobs per associated Agent", and that more associated Agents raise that number. In version 9.0.22 BMC added a Java-based Agentless Host that communicates with a UNIX Agent over Secure Shell and "performs up to 400 concurrent job executions".

The trade-off is features. BMC's architecture page says the main advantages of Agents over Remote Hosts are that Agents "support counters and multiple types of shouts": Agents can use features that need a Control-M counter, such as file watching, Agent utilities, and application plug-ins, while Remote Host support for shouts (notifications) "is limited to e-mail shouts and Control-M/Server shouts".

### 3.5 Plug-ins, Integrations, and Connection Profiles

Plug-ins let a Control-M job drive an outside application, such as a database, SAP, Hadoop, a file transfer, or a cloud service. A **connection profile** holds "access methods and security credentials for a specific application that runs jobs for an installed plug-in", so the credentials live in one managed place rather than in each job. Control-M Application Integrator lets a site build its own job types for applications that BMC does not already cover.

---

## 4. Jobs

A job definition tells Control-M four things. BMC's "Creating a Job" page groups the job attributes under exactly these headings:

1. **General:** what the job is and where it runs.
2. **Scheduling:** when the job is due (Section 6).
3. **Prerequisites:** what must be true before it can start (Section 7).
4. **Actions:** what Control-M does before, during, or after the job runs.

### 4.1 General Attributes

Some of the general attributes from BMC's documentation:

| Attribute | Meaning |
| --- | --- |
| Job Type | The kind of work, such as an operating system job or an integration job. |
| Job Name | 1 to 64 characters, case sensitive. It must be unique within its folder, and cannot be the same as the parent folder or sub-folder. |
| Description | Free text, up to 4,000 characters. |
| Control-M/Server | The Server that processes the job. |
| Host/Host Group | The Agent computer, Remote Host, or host group where the job is submitted. |
| Parent Folder | The folder, or folder and sub-folder, that holds the job. |
| Application and Sub-application | Descriptive names for grouping related jobs, for example Application "Finance" and Sub-application "Payroll". The jobs do not have to run at the same time. |
| Run as Dummy | The job is not submitted; it only performs its post-processing actions. This is useful for keeping a dependency chain intact when the real work is not needed. |

Every job also has a **Run as** user: the operating system or application user whose authority the job runs under.

### 4.2 Job Types

The simplest job types are the **operating system job**, which runs a command or a script on UNIX, Linux, or Windows, and the **dummy job**, which does no work but can carry dependencies and actions. Beyond these, BMC's Control-M SaaS job type list names well over a hundred job types. A sample, grouped loosely:

| Area | Examples of job types |
| --- | --- |
| Operating systems and mainframe | OS Job, z/OS Job, Dummy Job, Micro Focus Job |
| Files | File Transfer Job, File Watcher Job |
| Databases and data integration | Databases Job, Informatica Job, IBM DataStage Job, dbt Job, Fivetran Job, Talend Data Management Job |
| Business applications | SAP Business Warehouse Job, SAP Datasphere Job, Oracle JD Edwards EnterpriseOne Job |
| Amazon Web Services | AWS Lambda Job, AWS Glue Job, AWS Step Functions Job, Amazon EMR Job, AWS Mainframe Modernization Job |
| Microsoft Azure | Azure Functions Job, Azure Data Factory Job, Azure Logic Apps Job, Microsoft Fabric Job |
| Google Cloud | GCP BigQuery Job, GCP Dataflow Job, GCP Composer Job, GCP Vertex AI Job |
| Other workflow and automation tools | Apache Airflow Job, Apache NiFi Job, Kubernetes Job, Jenkins Job, GitHub Actions Job, Terraform Job, UiPath Job, Automation Anywhere Job |
| Web services and messaging | Web Services REST Job, Web Services SOAP Job, IBM MQ Job, RabbitMQ Job |
| Service levels | SLA Management Job |

The SLA Management Job is worth a note: SLA stands for service level agreement, the promised completion time for a business service. BMC's overview of Control-M SaaS describes adding this job to a workflow "to define and keep track of the flow SLA".

### 4.3 Actions Before, During, and After a Job

BMC describes actions as "additional types of tasks that Control-M automatically performs before, during, or after a job executes". They include:

- **Events:** add or delete an event based on the run date (Section 7).
- **Notifications before job completion:** for example, a message when the job has not been submitted by a given time, when it runs longer than expected, or when it has not finished by a given time.
- **If-Actions:** an action taken when a condition you define is met, such as sending mail when the job ends not OK, rerunning the job, or setting it to OK.
- **Notifications after job completion.**
- **Capture from job output:** save part of the job output into a variable.
- **Output handling:** copy, move, or print the job output when the job ends OK.

Older Control-M documentation calls If-Actions "On/Do Actions". BMC's page about Control-M SaaS lists this among the terminology changes (Section 14.3).

---

## 5. Folders

BMC describes folders as "containers that help you organize your job processing definitions". Jobs with similar schedules can be stored together, and each scheduling folder is assigned to a specific Control-M/Server.

### 5.1 Kinds of Folder

| Folder type | What BMC says |
| --- | --- |
| **Regular folder** | "A folder that contains jobs with similar scheduling criteria. Jobs in a regular folder are processed independently of each other." |
| **SMART folder** | "A folder that contains an extended set of definition parameters that are applied to the jobs as a whole." Jobs and sub-folders in a SMART folder "can inherit scheduling definitions from the SMART Folder that contains them". |
| **Sub-folder** | "A folder nested inside a SMART folder." Only Control-M/Server for Distributed Systems supports sub-folders in SMART folders. |

The Automation API documentation uses slightly different names for the same idea. It describes a "Folder" whose definitions are inherited by the jobs inside, and a "Simple folder" that "groups together a collection of jobs" but whose definitions "are not inherited by jobs within the folder". The examples in Section 9 use the Automation API names.

BMC gives this example of why SMART folders matter: "You can define post-processing tasks that Control-M should perform when all the jobs in a SMART folder successfully end. The submission criteria of the jobs are now dependent on the scheduling parameters of the folder."

### 5.2 How a Folder Is Ordered

A SMART folder has an **Order Method**, which decides how its jobs get into the day's run:

- **Automatic (Daily):** at the same time each day, called the **New Day time**, each Control-M/Server runs the New Day procedure, which among other tasks schedules the day's jobs and runs maintenance and cleanup. New Day orders the folder or its jobs.
- **None (Manual Order):** the folder is not ordered automatically.
- **Specific User Daily:** the folder is assigned to a named User Daily job. User Daily jobs "whose sole purpose is to order jobs" can be scheduled at different times through the day, which spreads the load away from the New Day time.

```mermaid
flowchart LR
    F["SMART folder<br/>Finance_EndOfMonth"]
    subgraph SF1["Sub-folder: Finance_US"]
        direction TB
        J1["Process_Finance_US"]
        J2["Calculate_US"]
        J3["Update_US_DB"]
        J1 -->|"event"| J2
        J2 -->|"event"| J3
    end
    subgraph SF2["Sub-folder: Finance_Australia"]
        direction TB
        J4["Process_Finance_AU"]
        J5["Calculate_AU"]
        J6["Update_AU_DB"]
        J4 -->|"event"| J5
        J5 -->|"event"| J6
    end
    F --- SF1
    F --- SF2
```

This diagram follows the end-of-month finance example in BMC's "Introduction to Control-M SaaS". In that example the folder Finance_EndOfMonth contains folders for United States and Australian finances, each with three jobs: one processes the finance information with an operating system script, one performs the calculations, and one updates the relevant database. The arrows are the event dependencies between predecessor and successor jobs.

---

## 6. Scheduling

BMC states: "Scheduling criteria determine the date and time when your SMART folder, sub-folder, and jobs execute." Scheduling can be set on a SMART folder (using a rule-based calendar), on a sub-folder (using a rule-based calendar of its parent), and on a job.

### 6.1 Choosing the Days

For a job, BMC lists these scheduling choices: every day; none (run only manually); specific dates; use the parent schedule; or an advanced schedule. The advanced schedule can combine:

- **Week days:** particular days of the week, or a particular day in a particular week of the month. BMC's example is a job that runs "on a Monday in W1, and on a Tuesday and Thursday in W2".
- **Month days:** particular days of the month, or days counted back from the end of the month. BMC explains that "If you select L1, then the job runs on the last day of the month."
- **Months:** particular months of the year, for example January and September only.

### 6.2 Calendars

A **calendar** is "a reusable job schedule that you can apply to many jobs, which enables you to perform scheduling changes from a single location". A **rule-based calendar** is a named set of scheduling rules. A SMART folder can list rule-based calendars to **use** (dates when it runs) and to **exclude** (dates when it does not run). BMC gives the example of selecting the EVERYDAY rule-based calendar together with a calendar that excludes weekends and holidays, so that jobs "will run every day that is not a weekend or holiday".

A **confirmation calendar** handles holidays. BMC describes it as a timetable and policies that Control-M applies "whenever the working days in an RBC do not match the working days in a selected regular or periodic calendar" (RBC is BMC's short form of rule-based calendar). When a job is due on a day that the confirmation calendar marks as not a working day, the exception policy can:

- **Disable Run:** prevent the job from running;
- **Run on Next Confirmed Day and Shift:** move it to the next day allowed by both calendars, then shift it by a further number of days;
- **Run on Previous Confirmed Day and Shift:** the same, but moving backwards.

The shift can be from 62 days backward to 62 days forward.

### 6.3 Time Windows, Time Zones, and Repeats

- **From** sets the earliest time a job or folder can execute: either as soon as its prerequisites are met, or not before a chosen time.
- **To** sets the latest time: until the end of the day (the next New Day time), until a chosen time, or, with the "allow submission past next New Day" option, indefinitely.
- **Time Zone** sets the time zone used for the schedule. BMC's example is an Agent in Sydney whose SMART folder should run at 09:00 in Hawaii.
- **Cyclic** makes a job or SMART folder run several times in one day, at an interval, a sequence of intervals, or specific times. **Maximum Reruns** limits how many times.
- **Keep Active** keeps a SMART folder active for extra days after its run date if it could not run on that date.

### 6.4 The New Day

The New Day is the start of the Control-M working day. BMC's monitoring documentation says that every day at the New Day time, each Control-M/Server removes folders from the Monitoring domain unless something is unfinished: a folder stays if at least one job ended not OK, if at least one job did not start, or if a job is still executing or held. The New Day time does not have to be midnight; BMC's example sets it to 6:00 am, so the working day of 4 August runs until 6:00 am on 5 August.

BMC's SaaS monitoring page also gives capacity figures: "Each Control-M/Server can perform up to 150,000 executions per day, but you can only run 20,000 job definitions during New Day. You must run the remaining job definitions with User Dailies."

```mermaid
flowchart TD
    ND["New Day time<br/>start of the Control-M day"]
    ORD["Order folders whose Order Method<br/>is Automatic and whose<br/>schedule matches today"]
    UD["User Daily jobs order their<br/>assigned folders later in the day"]
    AJ[("Active Jobs for today")]
    CHK{"Time window open and<br/>all prerequisites met?"}
    SUB["Submit the job to its<br/>Agent or Remote Host"]
    END["Job ends OK or Not OK.<br/>Post-processing actions run,<br/>events are added or deleted"]
    NEXT["Successor jobs that were waiting<br/>for those events are checked again"]
    CLEAN["Next New Day: finished folders<br/>are removed, unfinished ones stay"]

    ND --> ORD --> AJ
    UD --> AJ
    AJ --> CHK
    CHK -->|"not yet"| CHK
    CHK -->|"yes"| SUB --> END --> NEXT --> CHK
    END --> CLEAN
```

---

## 7. Dependencies, Events, and Resources

BMC calls the conditions that control whether a job may start its **prerequisites**: "submission criteria that must be met for a folder, sub-folder or job to run. When all job prerequisites and scheduling criteria are met, jobs are submitted for execution." The prerequisites are user confirmation, waiting for events, and resources.

### 7.1 Events

BMC defines events as "dependencies between jobs or SMART folders on a shared Control-M/Server. Events enable successor jobs or SMART folders to begin execution once their predecessor entities finish execution." An event has a **name** and a **date**. A job can:

- **wait for** one or more events before it runs;
- **add** events after it runs, which releases the jobs waiting for them;
- **delete** events after it runs, which is how an event is cleared so that it does not release a job again later by mistake.

In the graphical interface, an event is drawn by dragging an arrow from the predecessor job to the successor job. BMC's example shows Finance_Australia, Finance_UK, and Finance_USA starting once Finance_Beginning_of_Month completes successfully, and Finance_End_of_Month starting once all three of those have completed.

The date attached to an event matters when work crosses midnight or runs on different days. BMC lists date choices such as the run date (the default), any date, no date, the previous run date, the next run date, a specific date, and an offset of up to 999 days in the past or future.

When a job waits for several events, they can be combined with AND and OR and with parentheses. In jobs-as-code definitions the default relationship is AND.

In older Control-M versions and documentation, events were called **conditions**. BMC lists "Condition > Event" among the terminology changes in Control-M SaaS.

### 7.2 User Confirmation

A job can be set to need manual confirmation. BMC says "Jobs with user confirmation status, require manual confirmation for job execution." The Monitoring domain shows such a job as "Waiting for a user confirmation".

### 7.3 Global Events

A **global event** is a dependency "between jobs or SMART folders on different Control-M/Servers". Global events must use a **global event prefix**, which decides which Control-M/Servers the global event operates between. The Enterprise Manager's Global Conditions Server distributes them. BMC's example connects the SMART folder Bill_Monthly on one Server to its successor Pay_Monthly on another Server.

### 7.4 When a Predecessor Is Not Scheduled: Adjust Events

A dependency chain can break on days when a job in the middle is not scheduled. BMC's example: in a folder with jobs A, B, and C, if job B is not scheduled to run, job C cannot run. **Adjust Events** decides what happens:

| Setting | Effect |
| --- | --- |
| Yes | Control-M removes the wait for events that the unscheduled job would have satisfied, so the successor can run. |
| No | Nothing is adjusted, and the successor stays waiting. |
| Dummy | Control-M runs the unscheduled job as a dummy job, which keeps all the events. On distributed systems this needs a system parameter to be set. |
| Bridge | Connects the scheduled jobs around the unscheduled ones and keeps their order. BMC's example: jobs A and C run every day and job B runs Monday to Saturday; on Sunday the bridge lets C run after A. Supported in Control-M/Server 9.0.21 and higher. |

```mermaid
flowchart TB
    subgraph NORMAL["Monday to Saturday: all three jobs scheduled"]
        direction LR
        A1["Job A<br/>daily"] -->|"event A to B"| B1["Job B<br/>Monday to Saturday"] -->|"event B to C"| C1["Job C<br/>daily"]
    end
    subgraph SUNDAY["Sunday with Bridge: Job B not scheduled"]
        direction LR
        A2["Job A<br/>daily"] -->|"bridge links A to C"| C2["Job C<br/>daily"]
        B2["Job B<br/>not scheduled today"]
    end
    NORMAL ~~~ SUNDAY
```

### 7.5 Resources: Locks and Pools

Resources control sharing rather than order.

- **Lock resources** (called control resources in older documentation) stop jobs that must not overlap from running together. A lock is **shared** or **exclusive**. BMC's example: a job called DeductCharges needs exclusive control of a file called AcctBalance, so Control-M submits it only when no other job is using AcctBalance.
- **Resource pools** (called quantitative resources in older documentation) control access to a resource that several jobs share at the same time. A job asks for a quantity, which cannot be more than the pool's total, and waits if that quantity is not free.

```mermaid
flowchart TD
    P["Predecessor job<br/>Load_Staging_Tables<br/>ends OK"]
    E1(["Event added:<br/>Load_Staging_Tables-TO-Build_Report"])
    S["Successor job<br/>Build_Report"]
    Q1{"Has the event<br/>been added?"}
    Q2{"Time window<br/>open?"}
    Q3{"Lock resource<br/>Report_Database<br/>available?"}
    Q4{"Resource pool<br/>Database_Sessions<br/>has a free unit?"}
    GO["Build_Report<br/>is submitted"]
    W["Build_Report waits.<br/>Waiting Info shows<br/>what it is waiting for"]

    P --> E1 --> Q1
    S --> Q1
    Q1 -->|"no"| W
    Q1 -->|"yes"| Q2
    Q2 -->|"no"| W
    Q2 -->|"yes"| Q3
    Q3 -->|"no"| W
    Q3 -->|"yes"| Q4
    Q4 -->|"no"| W
    Q4 -->|"yes"| GO
```

---

## 8. Monitoring

BMC describes the Monitoring domain as the place to "monitor and control job executions and post-processing in your active environment", where the active environment is the set of jobs and SMART folders scheduled for the current Control-M day. Operators use:

- **Dashboard:** a high-level numeric and graphical view of job statuses and execution figures in a viewpoint.
- **Viewpoints:** filtered views of the active jobs.
- **Service Management:** monitoring of service level agreement services and user-defined services.
- **Job Management:** finding, analysing, editing, and changing jobs to fix or bypass a problem.
- **Alerts:** alerts for circumstances relevant to the workflow.

### 8.1 Viewpoints

A **viewpoint** is "a filtered view of folders and jobs in your active environment" that shows real-time execution status across several Control-M/Servers and Agents. A viewpoint is shaped by a hierarchy (how jobs are grouped on screen), an optional collection filter, and a filter. Viewpoints can be public (shared) or private. Control-M saves the active environment every day, so operators can open viewpoints on historical data; BMC's example is an operator who opens the past three days of viewpoints to find when a folder first ended not OK. BMC's viewpoints page says a viewpoint can show up to 60,000 jobs. The version 9.0.27 release notes say a workspace now displays up to 20,000 jobs and folders and a viewpoint up to 60,000 entities, and that the Monitoring domain refreshes every 5 seconds.

### 8.2 Job Statuses

BMC lists these statuses for jobs and folders in the Monitoring domain:

| Status | Notes from BMC |
| --- | --- |
| Ended OK | The job finished successfully. |
| Ended Not OK | If all jobs in a folder have ended and one ended not OK, the folder is not OK. |
| Executing | A folder stays executing until all its jobs have finished. |
| Waiting for a host (Agent) | No suitable host is available yet. |
| Waiting for an event | A predecessor event has not been added. |
| Waiting for a resource | A lock resource or resource pool is not available. |
| Waiting for a user confirmation | The job needs manual confirmation. |
| Unknown status | Control-M cannot determine the status. |

### 8.3 Finding Out Why a Job Is Waiting

Each job in the Monitoring domain has a **Log**, which "lists every job status change, such as job execution start and completion times, and how the job ended"; an **Output** tab showing the job output; and a **Waiting Info** tab, which "lists the events, resources, and job predecessors that the selected job is waiting for before it can begin execution". Waiting Info is usually the quickest way to answer the question operators ask most: why has this job not started?

Operators can also intervene, for example by holding a job, releasing it, rerunning it, confirming it, or adding a missing event by hand. BMC notes that the Events tool lets users "add or delete events, monitor active events in your workflow, and search for specific event information".

---

## 9. How Workflows Are Defined, Including Jobs as Code

### 9.1 Defining Workflows in the Graphical Interface

In Control-M Web, workflows are designed in the **Planning** domain, in a working area called a **workspace**. BMC's "Creating a Job" procedure starts by dragging a job type from the Add Job list into a folder or sub-folder in the workspace, then filling in the General, Scheduling, Prerequisites, and Actions tabs. Dependencies are drawn by dragging an arrow from one job to the next. Site standards, which BMC describes through Control-M Workload Change Manager, let an organisation define rules that folder and job definitions must comply with.

### 9.2 Jobs as Code with the Automation API

BMC describes the Control-M Automation API as providing "an automated interface to perform Control-M functionalities, such as test, run and deploy job definitions and packages to Control-M. You can manage job workflows as code, similar to the way modern configuration management solutions manage infrastructure as code." Commands can be run "with a REST API request or a command line interface (CLI) utility", where REST (Representational State Transfer) is the common style of web service call. BMC adds that workflows can be checked into source control with the rest of a project's files.

The typical cycle, as shown in BMC's "Creating Your First Job Flow" tutorial, is:

1. **Write** the definitions as JSON, or generate them from Python with the Control-M Python Client.
2. **Build** them (`ctm build`), which asks Control-M to validate the definitions and reports how many folders and jobs were successful.
3. **Run** them (`ctm run`), which returns a run identifier.
4. **Check** the run (`ctm run status`) and fetch job output (`ctm run job:output::get`).

Definitions can also be deployed (`ctm deploy`) so that they are stored in Control-M and run on their schedule.

In version 9.0.27, promotion between environments such as development and production is done with the Automation API and a **deploy descriptor**, a JSON file of transformation rules. BMC says promotion "is not yet available in Control-M Web" in that version.

BMC also offers **Control-M Workbench**, described in its repository as "a no-cost, self-service, standalone development environment" for coding, debugging, and testing jobs in JSON or Python.

### 9.3 Worked Example: An End-of-Month Finance Flow in JSON

The example below defines a folder called `Finance_EndOfMonth` with three jobs that run in sequence: `Extract_Ledger`, then `Calculate_Totals`, then `Publish_Report`. It is modelled on BMC's end-of-month finance example and uses only properties shown in BMC's Automation API code reference and tutorial. The user name `finance_batch` and the script folder `/opt/finance/scripts` are example values for a site to replace with its own.

```json
{
  "Finance_EndOfMonth": {
    "Type": "Folder",
    "Application": "Finance",
    "SubApplication": "EndOfMonth",

    "When": {
      "WeekDays": ["MON", "TUE", "WED", "THU", "FRI"],
      "FromTime": "2200"
    },

    "Extract_Ledger": {
      "Type": "Job:Command",
      "Command": "extract_ledger.sh",
      "RunAs": "finance_batch"
    },

    "Calculate_Totals": {
      "Type": "Job:Command",
      "Command": "calculate_totals.sh",
      "RunAs": "finance_batch"
    },

    "Publish_Report": {
      "Type": "Job:Script",
      "FilePath": "/opt/finance/scripts",
      "FileName": "publish_report.sh",
      "RunAs": "finance_batch"
    },

    "FinanceFlow": {
      "Type": "Flow",
      "Sequence": ["Extract_Ledger", "Calculate_Totals", "Publish_Report"]
    }
  }
}
```

Reading it from top to bottom:

- `Finance_EndOfMonth` is the folder. Its `"Type": "Folder"` makes it a folder whose settings are inherited by the jobs inside it.
- `Application` and `SubApplication` label the jobs for grouping and filtering, for example in viewpoints.
- `When` sets the schedule for the folder, and so for its jobs: Monday to Friday, and not before 22:00 (`FromTime` is written as hours and minutes).
- `Extract_Ledger` and `Calculate_Totals` are command jobs: each runs one operating system command.
- `Publish_Report` is a script job: it runs the script file named by `FilePath` and `FileName` on the host where the job runs.
- `RunAs` names the user whose authority each job runs under.
- `FinanceFlow` is a Flow object. BMC says: "The Flow object type allows you to define order dependency between jobs in folders and sub-folders. A job must end successfully for the next job in the flow to run." The `Sequence` lists the three jobs in order, so Control-M creates the events that make each job wait for the one before it.

### 9.4 The Same Dependencies Written Out as Events

A Flow is a shorthand. The same chain can be written explicitly with events, which is useful when the dependencies are not a simple straight line, or when events are shared with jobs elsewhere. This version leaves out the Flow and gives each job its wait, add, and delete events:

```json
{
  "Finance_EndOfMonth": {
    "Type": "Folder",
    "Application": "Finance",
    "SubApplication": "EndOfMonth",
    "When": {
      "WeekDays": ["MON", "TUE", "WED", "THU", "FRI"],
      "FromTime": "2200"
    },

    "Extract_Ledger": {
      "Type": "Job:Command",
      "Command": "extract_ledger.sh",
      "RunAs": "finance_batch",
      "ExtractDone": {
        "Type": "AddEvents",
        "Events": [
          {"Event": "Extract_Ledger-TO-Calculate_Totals"}
        ]
      }
    },

    "Calculate_Totals": {
      "Type": "Job:Command",
      "Command": "calculate_totals.sh",
      "RunAs": "finance_batch",
      "WaitForExtract": {
        "Type": "WaitForEvents",
        "Events": [
          {"Event": "Extract_Ledger-TO-Calculate_Totals"}
        ]
      },
      "TotalsDone": {
        "Type": "AddEvents",
        "Events": [
          {"Event": "Calculate_Totals-TO-Publish_Report"}
        ]
      },
      "ClearExtract": {
        "Type": "DeleteEvents",
        "Events": [
          {"Event": "Extract_Ledger-TO-Calculate_Totals"}
        ]
      }
    },

    "Publish_Report": {
      "Type": "Job:Script",
      "FilePath": "/opt/finance/scripts",
      "FileName": "publish_report.sh",
      "RunAs": "finance_batch",
      "WaitForTotals": {
        "Type": "WaitForEvents",
        "Events": [
          {"Event": "Calculate_Totals-TO-Publish_Report"}
        ]
      },
      "ClearTotals": {
        "Type": "DeleteEvents",
        "Events": [
          {"Event": "Calculate_Totals-TO-Publish_Report"}
        ]
      }
    }
  }
}
```

How the chain works:

- When `Extract_Ledger` ends, its `AddEvents` entry adds the event `Extract_Ledger-TO-Calculate_Totals`. No date is given, so the event carries the Control-M order date, which BMC documents as the default.
- `Calculate_Totals` has a `WaitForEvents` entry for that same event name, so it cannot start until `Extract_Ledger` has added it.
- When `Calculate_Totals` ends, it adds `Calculate_Totals-TO-Publish_Report`, and its `DeleteEvents` entry removes the event it waited for, so the event does not linger.
- `Publish_Report` waits for the second event and deletes it when it ends.

The event names follow the pattern "predecessor-TO-successor", a common naming style for Control-M events, which makes each name show which job adds it and which job waits for it. Any unique name would work, as long as the job that adds the event and the job that waits for it use exactly the same name.

### 9.5 The Same Flow in Python

BMC publishes the Control-M Python Client, described as "a python library that enables you to design, schedule and run your Control-M workflows programmatically". The program below builds the same three-job flow. It follows the patterns in BMC's Python Client documentation: `Folder`, `JobCommand`, `JobScript`, `workflow.add`, and `workflow.chain`.

```python
# finance_end_of_month.py
# Builds the Finance_EndOfMonth folder with three jobs in sequence,
# using the Control-M Python Client published by BMC.

from ctm_python_client.core.workflow import Workflow, WorkflowDefaults
from ctm_python_client.core.comm import Environment
from aapi import *   # Folder, JobCommand, JobScript and the other definition classes

# Connect to a Control-M Workbench on this computer. Workbench is BMC's
# no-cost local development environment for Control-M jobs as code.
# Any login details used here are the Workbench defaults, not real secrets.
workflow = Workflow(
    Environment.create_workbench(),
    WorkflowDefaults(run_as="finance_batch"),
)

# The folder. Its schedule (Monday to Friday, from 22:00) is inherited by its jobs.
folder = Folder(
    "Finance_EndOfMonth",
    application="Finance",
    sub_application="EndOfMonth",
    when=Folder.When(
        week_days=["MON", "TUE", "WED", "THU", "FRI"],
        from_time="2200",
    ),
)
workflow.add(folder)

# The three jobs.
extract = JobCommand("Extract_Ledger", command="extract_ledger.sh")
calculate = JobCommand("Calculate_Totals", command="calculate_totals.sh")
publish = JobScript(
    "Publish_Report",
    file_name="publish_report.sh",
    file_path="/opt/finance/scripts",
)

# chain() puts the jobs into the folder and connects them in order,
# so each job waits for the one before it to end successfully.
workflow.chain([extract, calculate, publish], inpath="Finance_EndOfMonth")

# Ask Control-M to validate the definitions. This needs a running
# Control-M Workbench or Control-M environment.
if workflow.build().is_ok():
    print("The workflow is valid.")

# Show the JSON that the Python definitions produce.
print(workflow.dumps_json())
```

### 9.6 What Was Checked, and What Was Not

- There is no Control-M installation and no Control-M Workbench on the shared computer, and Docker, which Workbench uses, is not installed. So none of these examples was built, deployed, or run by Control-M.
- The Control-M Python Client (version 2.6.8) was installed in a separate Python environment under `/workspace/control-m-research/pyenv/`. Creating a `Workflow` tries to log in to a Workbench, which failed because none is running. The folder and job objects could still be created on their own. Turning a folder with the three jobs and the wait and add events of Section 9.4 into JSON with the library produced the same structure: a folder holding the three jobs, `WaitForEvents` and `AddEvents` entries with the same event names, the application names, and the `When` schedule. The library gives the event entries internal names with random endings, such as `eventsToAdd_` followed by random letters, which is why Section 9.4 uses readable names instead.
- Both JSON examples were checked with a standard JSON reader and are valid JSON. That checks the text format only, not whether Control-M would accept the definitions.
- The Python example in Section 9.5 was not run as written, because its first step logs in to a Workbench.

---

## 10. Getting Results Back After Triggering Work

When a program, a script, or a person triggers Control-M work, the natural next question is whether that work succeeded or failed. This section shows how to trigger a run and then read its result back, using the Control-M Automation API from the command line and as REST (Representational State Transfer) web calls, and using the Control-M Python Client. The examples continue the end-of-month finance flow from Section 9.3: the folder `Finance_EndOfMonth` with the jobs `Extract_Ledger`, `Calculate_Totals` and `Publish_Report`.

None of these commands was run against Control-M, because there is no Control-M installation on the shared computer. The command syntax and the sample responses come from BMC's Automation API documentation and BMC's Python Client documentation, and each sample says where it comes from.

### 10.1 Two Ways to Trigger a Run

BMC documents two commands for starting work, and both return a **run identifier** (`runId`), which is the key used afterwards to ask how the run went.

| Command | What it starts | BMC's description |
| --- | --- | --- |
| `ctm run <jobDefinitionsFile>` | Jobs defined in a JSON file that is sent with the command. | "The run command enables you to run jobs on the Control-M environment. The command returns a runId, which you can use to check job status with the run status command." |
| `ctm run order <ctm> <folder> [jobs]` | Jobs that are already deployed and stored in Control-M. | "The run order command enables you to run deployed jobs on the Control-M environment. The command returns a runId, which you can use to check job status with the run status command." |

In `ctm run order`, `<ctm>` is the Control-M/Server name, `<folder>` is the folder to run, and `[jobs]` optionally names particular jobs in that folder. If no jobs are named, BMC says the default is all jobs in the folder.

One point matters for anything that checks results automatically. BMC's Automation API guidelines say the command line returns 0 for success and 1 for failure. That return code tells you whether the Automation API command itself worked, for example whether the run request was accepted. It does not tell you whether the jobs that were started ended OK. The result of the jobs is read afterwards with the status commands below.

### 10.2 Triggering the Finance Flow and Reading Its Status

The following walk-through uses the command line. The JSON file `finance_end_of_month.json` holds the folder from Section 9.3.

```bash
# Step 1: send the finance flow to Control-M and start it.
# Control-M answers with a run identifier (runId) and a status address (statusURI).
ctm run finance_end_of_month.json

# Step 2: ask how that run is going, using the runId from Step 1.
# Replace the runId below with the one that Step 1 returned.
ctm run status "ed40f73e-fb7a-4f07-a71c-bc2dfbc48494"
```

BMC's "Creating Your First Job Flow" tutorial shows the kind of answer Step 1 gives:

```json
{
  "runId": "ed40f73e-fb7a-4f07-a71c-bc2dfbc48494",
  "statusURI": "https://controlmEndPointHost/automation-api/run/status/ed40f73e-fb7a-4f07-a71c-bc2dfbc48494"
}
```

- `runId` identifies this particular run. BMC says it "enables job tracking during a specific run invoked by the same user".
- `statusURI` is the web address of the same status information, for callers that use REST instead of the command line.

The same tutorial shows the answer to Step 2 after its sample jobs had finished. The field names are the ones a finance flow would return too:

```json
{
  "statuses": [
    {
      "jobId": "IN01:0000p",
      "folderId": "IN01:00000",
      "numberOfRuns": 1,
      "name": "AutomationAPISampleFlow",
      "type": "Folder",
      "status": "Ended OK",
      "held": "false",
      "deleted": "false",
      "cyclic": "false",
      "startTime": "May 3, 2020 4:57:25 PM",
      "endTime": "May 3, 2020 4:57:28 PM",
      "estimatedStartTime": [],
      "estimatedEndTime": [],
      "outputURI": "Folder has no output",
      "logURI": "https://controlmEndPointHost/automation-api/run/job/IN01:0000p/log"
    },
    {
      "jobId": "IN01:0000q",
      "folderId": "IN01:0000p",
      "numberOfRuns": 1,
      "name": "CommandJob",
      "folder": "AutomationAPISampleFlow",
      "type": "Command",
      "status": "Ended OK",
      "held": "false",
      "deleted": "false",
      "cyclic": "false",
      "startTime": "May 3, 2020 4:57:26 PM",
      "endTime": "May 3, 2020 4:57:26 PM",
      "estimatedStartTime": [],
      "estimatedEndTime": [],
      "outputURI": "https://controlmEndPointHost/automation-api/run/job/IN01:0000q/output",
      "logURI": "https://controlmEndPointHost/automation-api/run/job/IN01:0000q/log"
    }
  ],
  "startIndex": 0,
  "itemsPerPage": 25,
  "total": 3
}
```

This is BMC's published sample for its own tutorial flow, shortened here by leaving out the third entry, `ScriptJob`, which has the same fields as `CommandJob`. It was not produced by a run of the finance flow.

Reading the fields:

| Field | What it tells you |
| --- | --- |
| `status` | The result so far. "Ended OK" means the job or folder finished successfully; "Ended Not OK" means it failed. While work is still going, the status can be "Executing" or one of the waiting statuses, such as "Wait Condition" (waiting for an event) or "Wait Host". |
| `name` and `type` | Which job or folder this entry describes. The folder itself has an entry, and its status sums up its jobs. |
| `jobId` | The identifier of this job run, written as the server name, a colon, and an order identifier, for example `IN01:0000q`. The log and output commands in Section 11 need this value. |
| `folderId` | The identifier of the folder that holds the job. |
| `numberOfRuns` | How many times the job has run. |
| `startTime` and `endTime` | When the job started and ended. An empty `endTime` means it has not ended yet. |
| `held`, `deleted`, `cyclic` | Whether the job is held, deleted, or defined to repeat. |
| `outputURI` and `logURI` | Web addresses for the job output and the job log. For a folder, or a job that has not run, `outputURI` holds a short message instead, such as "Folder has no output". |
| `startIndex`, `itemsPerPage`, `total` | Paging information. BMC says each page holds 25 items, and `startIndex` can be given to read the next page. |

BMC's Run Service page also shows a `completion` field at the top of a status response, with the values "Completed" or "Pending". BMC says: "If the value is Pending, you can run the run status command again until the value changes to Completed." So a program that waits for a result should keep asking until the run is complete, and then look at the `status` of each job.

The earlier sample in the same BMC tutorial shows a run that had not finished: the folder was "Executing", one job was "Wait Host", and the other was "Wait Condition". Those are not failures; they mean the work has not finished yet.

```mermaid
flowchart TD
    T["Trigger the work<br/>ctm run finance_end_of_month.json<br/>or ctm run order FINANCE_SERVER Finance_EndOfMonth"]
    R["Control-M returns a runId"]
    S["Ask for the status<br/>ctm run status runId"]
    P{"Is the run finished,<br/>and what is each job's status?"}
    OK["Ended OK<br/>the work succeeded"]
    BAD["Ended Not OK<br/>read the job log and job output<br/>(Section 11)"]
    W["Executing or waiting<br/>ask again later"]

    T --> R --> S --> P
    P -->|"finished successfully"| OK
    P -->|"finished with a failure"| BAD
    P -->|"not finished yet"| W
    W --> S
```

### 10.3 Triggering a Folder That Is Already Deployed

If the finance folder has already been deployed to Control-M with `ctm deploy`, it can be started by name instead of by sending the JSON file again. BMC's example of this command is:

```bash
# BMC's example: run the deployed folder AutomationAPISampleFlow
# on the Control-M/Server named IN01.
ctm run order IN01 AutomationAPISampleFlow

# The same pattern for the finance folder, on an example server name.
# FINANCE_SERVER is an example value for a site to replace with its own server name.
ctm run order FINANCE_SERVER Finance_EndOfMonth

# To run only one job from that folder, name the job after the folder.
ctm run order FINANCE_SERVER Finance_EndOfMonth Publish_Report
```

BMC's sample answer to its own example is:

```json
{
  "runId": "e0ddf056-4497-49f7-9d8b-25758b132bd6",
  "statusURI": "https://ec2-54-201-124-17.us-west-2.compute.amazonaws.com:8443/automation-api/run/status/e0ddf056-4497-49f7-9d8b-25758b132bd6"
}
```

From here the steps are the same as in Section 10.2: pass the returned `runId` to `ctm run status`.

BMC also documents optional settings for `ctm run order` in a JSON configuration file given with `-f`, such as `hold` (hold the jobs before they start), `ignoreCriteria` (run even if the scheduling criteria are not met, true by default), `orderDate` (the workday, written as year, month and day), and `variables` (values passed to the jobs for this run).

### 10.4 Asking About Jobs Without a Run Identifier

A run identifier only tracks a run started by the same user through the Automation API. For jobs that were started by the daily schedule, BMC provides a search:

```bash
# BMC's example search: jobs whose names start with Finance,
# in application app1 or app2, that ended OK, ended not OK, or are executing.
ctm run jobs:status::get -s "jobname=Finance*&application=app1,app2&status=Ended OK,Ended Not OK,Executing"

# The same idea for the finance folder: every job in Finance_EndOfMonth.
ctm run jobs:status::get -s "folder=Finance_EndOfMonth"
```

BMC lists the status values that can be searched for as "Ended OK", "Ended Not OK", "Wait User", "Wait Resource", "Wait Host", "Wait Condition", "Executing" and "Status Unknown". To look at one job run only, BMC documents `ctm run job:status::get <jobId>`, which "enables you to view a specific job run status".

If a job is waiting and has not started, `ctm run job::waitingInfo <jobId>` shows why. BMC says it displays "the reasons why a waiting job was not yet executed (for example: missing conditions, resources, hosts, or users)".

### 10.5 The Same Steps as REST Calls

BMC says the command line and the REST interface "execute the same commands, but they use a different syntax". Every REST call must carry an authentication token in the request header named `x-api-key`. Tokens are secrets, so none is shown here; in the examples below the token is read from a variable that the caller sets beforehand.

| Step | Command line | REST call, as documented by BMC |
| --- | --- | --- |
| Start jobs from a JSON file | `ctm run <jobDefinitionsFile>` | `POST` to `$endpoint/run`, sending the file as `jobDefinitionsFile` |
| Start a deployed folder | `ctm run order <ctm> <folder> [jobs]` | `POST` to `$endpoint/run/order` with a JSON body naming the server and folder |
| Read the status of a run | `ctm run status <runId>` | `GET` `$endpoint/run/status/$runId` |
| Read one job's status | `ctm run job:status::get <jobId>` | `GET` `$endpoint/run/job/$jobId/status` |

```bash
# $endpoint is the Automation API address of the Control-M environment.
# $token holds the authentication token. It is a secret and is never written into a document.

# Start the finance flow from its JSON file.
curl -H "x-api-key: $token" -X POST \
  -F "jobDefinitionsFile=@finance_end_of_month.json" \
  "$endpoint/run"

# Read the status of the run, using the runId returned above.
runId="ed40f73e-fb7a-4f07-a71c-bc2dfbc48494"
curl -H "x-api-key: $token" "$endpoint/run/status/$runId"

# Read the status of one job, using its jobId from the status response.
jobId="IN01:0000q"
curl -H "x-api-key: $token" "$endpoint/run/job/$jobId/status"
```

BMC notes that Control-M Automation API is provided with a self-signed certificate, and that `-k` can be added to `curl` commands if that certificate should not be rejected. On a production system it is better to install a trusted certificate than to skip the check.

### 10.6 The Same Steps in Python

BMC's Python Client documentation has a page called "Monitoring Flows with Control-M Python Client". It says: "When you run a workflow, the return object is a RunMonitor, which enables you to check the workflow status and query for specific information of a Job, such as the output or logs." The example below follows that page and applies it to the finance flow of Section 9.5.

```python
# check_finance_run.py
# Starts the end-of-month finance flow and then reads back whether it worked.
# Follows BMC's "Monitoring Flows with Control-M Python Client" page.

import time
from ctm_python_client.core.workflow import Workflow, WorkflowDefaults
from ctm_python_client.core.comm import Environment
from aapi import *   # Folder, JobCommand, JobScript

# Connect to a Control-M Workbench on this computer.
# Any login details used here are the Workbench defaults, not real secrets.
workflow = Workflow(
    Environment.create_workbench(),
    WorkflowDefaults(run_as="finance_batch"),
)

# Build the same folder and chain as in Section 9.5.
folder = Folder("Finance_EndOfMonth", application="Finance", sub_application="EndOfMonth")
workflow.add(folder)
extract = JobCommand("Extract_Ledger", command="extract_ledger.sh")
calculate = JobCommand("Calculate_Totals", command="calculate_totals.sh")
publish = JobScript("Publish_Report", file_name="publish_report.sh",
                    file_path="/opt/finance/scripts")
workflow.chain([extract, calculate, publish], inpath="Finance_EndOfMonth")

# Start the workflow. run() returns a RunMonitor for this run.
run = workflow.run()

# Give the jobs a little time, as BMC's example does with a short sleep.
time.sleep(4)

# Print every job's status, indented by folder.
run.print_statuses()

# Read the status of one job as a status object, and look at its status attribute.
publish_status = run.get_status("Publish_Report")
print("Publish_Report:", publish_status.status)

# Decide whether the whole flow succeeded: every entry must be "Ended OK".
statuses = run.get_statuses()
failed = [s.name for s in statuses if s.status == "Ended Not OK"]
unfinished = [s.name for s in statuses
              if s.status not in ("Ended OK", "Ended Not OK")]

if failed:
    print("The flow failed. Jobs that ended not OK:", ", ".join(failed))
elif unfinished:
    print("The flow has not finished yet:", ", ".join(unfinished))
else:
    print("The flow succeeded: every job ended OK.")
```

BMC's page shows the printed status list for its own sample flow, first while the jobs were waiting and then after they finished:

```text
Run Status
--------------------------------------------------
TestMonitor  ...........................  Ended OK
    HelloWorld  ........................  Ended OK
    CountFiles  ........................  Ended OK
```

The same page shows the record returned by `get_status` for one job, including `'status': 'Ended OK'`, the `job_id`, and the `output_uri` and `log_uri` addresses. The last part of the program above, which sorts the jobs into failed, unfinished and successful, is written for this article from those documented status values; it is not a BMC sample.

BMC also documents `run_on_demand()`, which runs a job, folder or sub-folder "without using Workflow", and returns the same kind of monitor, so `print_statuses()` and `print_output()` can be used on its result. BMC says it requires Control-M/Enterprise Manager version 9.0.21.200 or later.

---

## 11. The Log and the Output: Finding Out What Went Wrong

When a job ends not OK, the status tells you that it failed, but not why. Control-M keeps two separate records for each job, and together they usually answer the question.

| Record | What it contains | How to fetch it |
| --- | --- | --- |
| **Job log** | Control-M's own record of the job. BMC describes it as the record that "lists every job status change, such as job execution start and completion times, and how the job ended". | `ctm run job:log::get <jobId>` |
| **Job output** | What the job itself produced: the commands it ran and the messages they printed, including error messages. | `ctm run job:output::get <jobId>` |

BMC's Python Client monitoring page puts the difference neatly in its own troubleshooting example. Of the log it says "In the logs we only see that it was ended not ok, so let's try the output", and of the output: "Notice that the output shows that the issue is that the command that we tried to run does not exist."

### 11.1 Fetching the Job Log

BMC documents `ctm run job:log::get <jobId> [runNo]` as the command that "enables you to access the job log of a specific job for job runs of the current day (that is, from after the current New Day procedure)". A successful answer is plain text. BMC adds that the log can be retrieved "only for jobs that are currently in the Active Jobs Database", the record of jobs scheduled for the current day. The optional run number chooses one run of the job; the SaaS page marks that option as added in 9.0.27.010 and says that if no run number is given, all runs are included.

```bash
# Fetch the job log for one job run.
# The jobId comes from the "jobId" field of the ctm run status answer (Section 10.2).
ctm run job:log::get "IN01:0000q"

# The same log through REST.
curl -H "x-api-key: $token" "$endpoint/run/job/$jobId/log?runNo=1"
```

### 11.2 Fetching the Job Output

BMC documents `ctm run job:output::get <jobId> [runNo]` to "view the output from job runs of the current day". If no run number is given, the default is the last run. A successful answer is plain text; errors come back as JSON.

```bash
# Fetch the output of the last run of one job.
ctm run job:output::get "IN01:0000q"

# Fetch the output of a particular run, for example the first run.
ctm run job:output::get "IN01:0000q" 1

# The same output through REST.
curl -H "x-api-key: $token" "$endpoint/run/job/$jobId/output?runNo=1"
```

BMC's first job flow tutorial shows the output of its successful command job, which ran `echo my 1st job`:

```text
> ctm run job:output::get "IN01:0000q"
+ echo my 1st job
my 1st job
```

### 11.3 A Worked Failure: The Log and the Output Side by Side

BMC's Python monitoring page runs a job called `Command` that tries to run `foo`, a command that does not exist, followed by a job called `Bye` that waits for it. The status list shows the failure and its effect on the next job:

```text
Run Status
--------------------------------------------------
TestMonitor  ...........................  Executing
    Command  ...........................  Ended Not OK
    Bye  ...............................  Wait Condition
```

The page then fetches the log of the failed job with `print(run.get_log('Command'))` and shows this log, which is BMC's published sample from a Control-M Workbench:

```text
Event Time            Message                                                                   Code
11:01:15 14-Jun-2022  ORDERED JOB:64; DAILY FORCED, ODATE 20220614                              5065
11:01:15 14-Jun-2022  FREED BY USER workbench                                                   5402
11:01:15 14-Jun-2022  SUBMITTED TO workbench                                                    5105
11:01:16 14-Jun-2022  STARTED AT 20220614110115 ON workbench                                    5101
11:01:16 14-Jun-2022  JOB STATE CHANGED TO Executing                                            5120
11:01:16 14-Jun-2022  ENDED AT 20220614110116. OSCOMPSTAT 127. RUNCNT 1                         5100
11:01:16 14-Jun-2022  Message from Agent: /home/workbench/ctm/sysout/CMD.LOG_00001k_00001       5169
11:01:16 14-Jun-2022  ENDED NOTOK. NUMBER OF FAILURES SET TO 1                                  5134
11:01:16 14-Jun-2022  JOB STATE CHANGED TO Analyzed                                             5120
11:01:16 14-Jun-2022  Job STATE CHANGED TO Post processed                                       5120
```

Reading the log line by line:

- `ORDERED` shows the job was placed into the active jobs for the order date (`ODATE`).
- `SUBMITTED TO workbench` and `STARTED AT` show where and when the job ran.
- `ENDED AT ... OSCOMPSTAT 127` gives the completion code returned by the operating system. A non-zero code means the command did not succeed.
- `Message from Agent` names the file that holds the job output.
- `ENDED NOTOK` is Control-M's verdict: the job failed.

The log shows that the job failed and with which completion code, but not the reason. The output does. The page fetches it with `run.print_output('Command')`:

```text
+ foo
/home/workbench/ctm/runtime/CMD.0000001k_001: line 2: foo: command not found
```

The second line is the operating system's message: the command `foo` was not found. That is the kind of detail an operator or a calling program needs in order to fix the problem.

The same two records can be fetched from the command line once the failed job's `jobId` is known from `ctm run status`:

```bash
# 1. Find the failed job and its jobId.
ctm run status "ed40f73e-fb7a-4f07-a71c-bc2dfbc48494"

# 2. Read Control-M's record of what happened to the job.
ctm run job:log::get "<jobId of the failed job>"

# 3. Read what the job itself printed, which usually holds the error message.
ctm run job:output::get "<jobId of the failed job>"
```

In Python, the same two records are read by job name from the run monitor:

```python
# Read the log and the output of a job that ended not OK.
print(run.get_log("Calculate_Totals"))        # Control-M's record of the job
run.print_output("Calculate_Totals")          # what the job itself printed
```

In Control-M Web, the same information is on the job in the Monitoring domain, under the **Log** and **Output** tabs described in Section 8.3.

```mermaid
flowchart TD
    F["A job ends not OK"]
    ID["Find its jobId<br/>ctm run status runId"]
    LOG["Job log<br/>ctm run job:log::get jobId<br/>ordered, submitted, started,<br/>ended, completion code, ENDED NOTOK"]
    OUT["Job output<br/>ctm run job:output::get jobId<br/>the commands and the error messages<br/>the job printed"]
    WHY["Why it failed,<br/>and what to fix"]

    F --> ID
    ID --> LOG
    ID --> OUT
    LOG --> WHY
    OUT --> WHY
```

---

## 12. Managed File Transfer, Including SFTP

### 12.1 What Control-M Managed File Transfer Is

Many batch flows begin or end with a file moving from one machine to another: a bank sending a payment file to a partner, a warehouse sending stock figures to head office, or a report being collected from a supplier. Control-M Managed File Transfer, usually shortened to Control-M MFT, is BMC's add-on for doing that inside Control-M, so that a file transfer is scheduled, watched and checked like any other job.

BMC describes it as follows: "Control-M Managed File Transfer (MFT) is a client and server solution that enables you to watch and transfer files from a local host to an Agentless Host, an Agentless Host to a local host, or an Agentless Host to another Agentless Host." BMC lists what it adds, including a built-in File Transfer Server, connection profiles with secure encryption and Secure Shell (SSH) keys, watching for files before transferring them, rerunning a transfer from the point where it failed, and a monitoring view of all file transfers. Because transfer jobs are ordinary Control-M jobs, they can use "advanced scheduling criteria, complex dependencies, resource pools, lock resources, and variables".

SFTP (SSH File Transfer Protocol) is one of the ways a transfer can travel. BMC's Automation API code reference lists connection profiles for file transfer over FTP (File Transfer Protocol), SFTP, FTPS (FTP over the secure sockets layer), AS2, the local file system, and cloud storage such as Amazon S3, Azure Storage and Google Cloud Storage. SFTP carries the transfer inside an SSH connection, so the files and the login are encrypted on the way.

BMC's documentation also uses the older name "Control-M for AFT" in places, for example when it says that Control-M for AFT jobs on one Agent and Control-M MFT jobs on another Agent cannot belong to the same host group.

### 12.2 How a File Transfer Job Is Defined

A File Transfer job has the job type `Job:FileTransfer`. BMC says such a job "can contain up to five different file transfer definitions, which are executed sequentially. Each definition can transfer one or more files or an entire directory and its subdirectories."

The job names its two ends through **connection profiles** (Section 3.5). BMC describes three kinds:

- **Single endpoint:** "A connection profile for a single host, which can serve as the file transfer source or destination." The job then names one profile as the source (`ConnectionProfileSrc`) and one as the destination (`ConnectionProfileDest`).
- **Dual endpoint:** "A connection profile for two hosts—the file transfer source and destination."
- **Group:** "A connection profile that bundles multiple, previously defined connection profiles, which enables you to transfer a file from one to multiple hosts in a single transfer."

BMC also says a connection profile can be **centralized**, stored in the Enterprise Manager database and available to all Agents, or **local**, stored on one Agent.

Each transfer inside the job has a source path (`Src`), a destination path (`Dest`), a transfer type (`Binary` for an exact byte-for-byte copy, or `Ascii` for text whose line endings are converted), and a transfer option. The default option, `SrcToDest`, copies from the source to the destination. Other options include `DestToSrc`, watching for a file before transferring it, listing directories, and synchronising two folders.

```mermaid
flowchart TD
    AG["Control-M/Agent with Control-M MFT installed<br/>runs the File Transfer job"]
    JOB["File Transfer job: Send_Ledger_To_Partner"]
    SRC["ConnectionProfileSrc: Finance_Local<br/>local file system"]
    T["FileTransfers<br/>source /opt/finance/out/ledger_eom.csv<br/>destination /incoming/ledger_eom.csv<br/>Binary, source to destination"]
    DST["ConnectionProfileDest: Partner_SFTP<br/>SFTP server, port 22"]
    L["Local folder<br/>/opt/finance/out"]
    P["Partner SFTP server<br/>sftp.partner.example"]

    AG --> JOB
    JOB --> SRC --> T --> DST
    L -->|"read the file"| T
    T -->|"send over SFTP"| P
```

### 12.3 Worked Example: Sending the End-of-Month Ledger by SFTP

The example continues the finance flow. After `Publish_Report` has produced the end-of-month ledger file, a new job, `Send_Ledger_To_Partner`, sends it to a partner's SFTP server. The host names, folder names and user names are example values for a site to replace with its own. No passwords or keys are written in the example.

**Step 1: the connection profiles.** One profile describes the local file system on the Agent, and one describes the partner's SFTP server. Both follow BMC's documented connection profile examples.

```json
{
  "Finance_Local": {
    "Type": "ConnectionProfile:FileTransfer:Local",
    "User": "finance_batch",
    "Centralized": true
  },

  "Partner_SFTP": {
    "Type": "ConnectionProfile:FileTransfer:SFTP",
    "Centralized": true,
    "HostName": "sftp.partner.example",
    "Port": "22",
    "User": "finance_partner",
    "HomeDirectory": "/incoming",
    "VerifyDestination": true
  }
}
```

- `Finance_Local` is a local file system profile. It names the operating system user `finance_batch` whose authority is used to read the file.
- `Partner_SFTP` is an SFTP profile. `HostName` and `Port` say where the partner's server is; BMC's SFTP example uses port 22, the usual SFTP port.
- `HomeDirectory` is optional and names the user's home directory on the server.
- `VerifyDestination` decides whether Control-M checks the size of the file at the destination after a successful binary transfer. BMC gives its default as true.
- BMC's own SFTP example includes a `Password` field, and its optional example uses `PrivateKeyName` to name a private key file instead. Both are left out here. BMC's parameter table says of the password: "Use Secrets in Code to not expose the password in the code." The credentials belong in the managed connection profile, not in a document or a source file.

The profiles are stored in Control-M with the deploy command, which BMC says "can receive definitions files for folders, jobs, calendars, connection profiles, and site standards":

```bash
# Store the two connection profiles in Control-M.
ctm deploy finance_transfer_profiles.json
```

**Step 2: the transfer job.** This JSON defines a folder `Finance_FileTransfers` with one File Transfer job. It is modelled on BMC's documented example "a file transfer from a local file system to an SFTP server", keeping only the settings needed for this transfer.

```json
{
  "Finance_FileTransfers": {
    "Type": "Folder",
    "Application": "Finance",
    "SubApplication": "EndOfMonth",

    "Send_Ledger_To_Partner": {
      "Type": "Job:FileTransfer",
      "Host": "finance_agent_host",
      "ConnectionProfileSrc": "Finance_Local",
      "ConnectionProfileDest": "Partner_SFTP",
      "NumberOfRetries": "3",
      "FileTransfers": [
        {
          "Src": "/opt/finance/out/ledger_eom.csv",
          "Dest": "/incoming/ledger_eom.csv",
          "TransferType": "Binary",
          "TransferOption": "SrcToDest",
          "AddTempFileSuffix": ".part"
        }
      ]
    }
  }
}
```

Reading it:

- `"Type": "Job:FileTransfer"` makes this a Managed File Transfer job rather than a command or script job.
- `Host` is the Agent computer that carries out the transfer. BMC says "An Agent must be installed on this host", and Control-M MFT is installed on the Agent.
- `ConnectionProfileSrc` and `ConnectionProfileDest` name the two profiles from Step 1, so the file goes from the local file system to the partner's SFTP server.
- `NumberOfRetries` is "the number of times to attempt to reconnect after a connection failure". BMC gives the range 0 to 99 and a default of 5.
- `Src` is the ledger file on the local machine, and `Dest` is where it is written on the partner's server.
- `TransferType`: `Binary` makes an exact copy.
- `TransferOption`: `SrcToDest` sends the file from the source to the destination.
- `AddTempFileSuffix` is optional. BMC describes it as "a temporary file suffix to attach to the destination file until the transfer completes successfully". The partner therefore does not see the final file name until the whole file has arrived.

To pull a file the other way, from the partner to the local machine, BMC's example uses `"TransferOption": "DestToSrc"`.

**Step 3: the same job in Python.** BMC's Python Client documentation shows `JobFileTransfer` and `FileTransfer`, and shows `ConnectionProfileFileTransferSFTP` for an SFTP profile.

```python
# finance_sftp_transfer.py
# Defines the Send_Ledger_To_Partner file transfer job with the
# Control-M Python Client, and prints the JSON it produces.

from ctm_python_client.core.workflow import Workflow, WorkflowDefaults
from ctm_python_client.core.comm import Environment
from aapi import *   # Folder, JobFileTransfer, FileTransfer

# Connect to a Control-M Workbench on this computer.
workflow = Workflow(
    Environment.create_workbench(),
    WorkflowDefaults(run_as="finance_batch"),
)

folder = Folder("Finance_FileTransfers", application="Finance",
                sub_application="EndOfMonth")

# One transfer: the ledger file, copied exactly, from source to destination.
ledger = FileTransfer(
    src="/opt/finance/out/ledger_eom.csv",
    dest="/incoming/ledger_eom.csv",
    transfer_type=FileTransfer.TransferType.Binary,
    transfer_option=FileTransfer.TransferOption.SrcToDest,
)

# The job names the local profile as the source and the SFTP profile
# as the destination, and tries to reconnect up to three times.
send = JobFileTransfer(
    "Send_Ledger_To_Partner",
    host="finance_agent_host",
    connection_profile_src="Finance_Local",
    connection_profile_dest="Partner_SFTP",
    number_of_retries="3",
    file_transfers=[ledger],
)
folder.job_list = [send]
workflow.add(folder)

# Show the JSON definition. Checking or running it needs a Control-M environment.
print(workflow.dumps_json())
```

### 12.4 Seeing Whether the Transfer Succeeded

A File Transfer job is a Control-M job, so the methods in Sections 10 and 11 apply to it unchanged.

```bash
# 1. Start the deployed transfer folder and keep the runId it returns.
ctm run order FINANCE_SERVER Finance_FileTransfers

# 2. Read the status of that run. Look for Send_Ledger_To_Partner
#    and read its "status" and its "jobId".
ctm run status "<runId from step 1>"

# 3. If it ended not OK, read Control-M's record of the job.
ctm run job:log::get "<jobId of Send_Ledger_To_Partner>"

# 4. Read the job output, which holds the transfer's own messages.
ctm run job:output::get "<jobId of Send_Ledger_To_Partner>"
```

- If `Send_Ledger_To_Partner` shows `"status": "Ended OK"`, the transfer job finished successfully.
- If it shows `"status": "Ended Not OK"`, the job log and the job output are the places to look for the reason, as in Section 11.

BMC also lists statuses for the individual files inside a Managed File Transfer job: Waiting, In Progress ("File is transferring"), Ended OK ("Transfer completed successfully"), Failed ("File failed to transfer"), Killed ("Transfer is canceled by request"), Abandoned ("File did not transfer due to a previous transfer that failed"), Skipped ("File transferred successfully in a previous attempt, but it is part of a job that failed"), and File Watching. These matter when one job transfers several files, because they show which file failed and which were never tried.

For watching many transfers at once, BMC provides the **Managed File Transfer domain** in Control-M Web, "the central viewing portal of all file transfers that were executed by File Transfer jobs". Its dashboard shows files by status over the last 24 hours, with the statuses Completed, In Progress, Failed, Completed with Errors, In queue, and Canceled. In its list view, BMC says, you can "select a file transfer and view details in the General, Job Output or Processing Rules Output tabs", and from the General tab the job name opens the job, where actions such as "rerunning the job or viewing the output or log" are available.

Where the log and output are kept: the job log and job output of a transfer job are fetched with the same commands as for any other job, `ctm run job:log::get` and `ctm run job:output::get`, or viewed on the job in the Monitoring domain. BMC notes that the output of pre-execution and post-execution commands "appears in the job output", and that a directory listing option writes the listing into the job output. No sample of a file transfer job's output was found in the BMC pages read for this article, so none is shown here.

### 12.5 What Was Checked, and What Was Not

- There is still no Control-M installation and no Control-M Workbench on the shared computer, and Docker is not installed. None of the commands, REST calls, Python programs or JSON definitions in Sections 10, 11 and 12 was run against Control-M.
- The command syntax was checked against the HTML of BMC's Run Service and Deploy Service pages, because the plain-text copies drop the argument names written in angle brackets.
- The JSON definitions in Section 12.3 were checked with a standard JSON reader. That checks the text format only, not whether Control-M would accept them.
- The Python programs were checked for Python syntax only. They were not run, because their first step connects to a Workbench. The Python Client 2.6.8 source installed earlier was read to confirm that `get_status` and `get_statuses` return status objects with `name` and `status` attributes, and that `JobFileTransfer`, `FileTransfer` and `ConnectionProfileFileTransferSFTP` exist.
- The Python objects in Section 12.3 were also created on their own with the Control-M Python Client 2.6.8 and turned into JSON by the library, without connecting to anything. The result matched the JSON in Section 12.3: the same folder, job type `Job:FileTransfer`, host, source and destination profiles, transfer paths, `Binary` and `SrcToDest`, and `NumberOfRetries` of "3". The Python example does not set `AddTempFileSuffix`, so that setting appears only in the JSON. The two connection profiles were checked the same way and produced the same types and fields as the JSON in Step 1.
- The example files are saved in `/workspace/dframework-docs/knowledge-base/examples/control-m/`: `finance_end_of_month.json` (the flow from Section 9.3, used by the run commands in Section 10), `check_finance_run.py` (Section 10.6), `check_results_commands.sh` (the commands of Sections 10 to 12 gathered for reference; it prints a note and runs nothing unless `RUN_CONTROL_M_COMMANDS=yes` is set), `finance_transfer_profiles.json`, `finance_sftp_transfer_job.json` and `finance_sftp_transfer.py` (Section 12.3).

---

## 13. Where Control-M Is Used

Control-M is used wherever an organisation has many scheduled or dependent background processes spread across different systems. BMC's product page describes it as orchestrating complex business workflows across platforms, and data pipelines "across multi-cloud and on-premises environments", and gives examples in financial fraud detection, supply chain, and telecommunications. The long job type list in Section 4.2 shows the same spread: mainframe jobs, operating system scripts, databases, file transfers, business applications such as SAP, the three large cloud providers, and newer data and pipeline tools.

BMC's customer stories give concrete examples:

- **ANZ Bank**, one of the largest banks in Australia and New Zealand, uses Control-M for workflow orchestration while modernising its infrastructure. Its product area lead for mainframe, NonStop, and batch infrastructure is quoted saying that overnight batch is "not good enough anymore".
- **The Bank of East Asia** uses Control-M "to manage tens of thousands of critical batch jobs and other business services" across "cloud, mainframe, Unix, Linux, and other environments". It chose Control-M for its orchestration of complex workflows, its time-based, event-based, and condition-based scheduling, and its cross-platform support.
- **Air Europa**, quoted in a BMC datasheet on moving to Control-M SaaS, says that managing its processes, including dependencies between transactional systems, data pipelines, data warehouse and data lake operations, and data quality rules, "would be unfeasible without Control-M SaaS".

The common thread is a central schedule that crosses platforms: a mainframe job can release a distributed job, which can start a cloud data pipeline, with one place to see whether the whole chain finished on time.

---

## 14. Self-Hosted Control-M and Control-M SaaS

### 14.1 Self-Hosted Control-M

In the self-hosted product, the customer installs and runs Control-M/Enterprise Manager, one or more Control-M/Servers, and their databases, on its own machines or cloud servers. The customer looks after installation, upgrades, high availability, disaster recovery, certificates, and database maintenance. The current self-hosted release is version 9.0.27, released in October or November 2026 (Section 2.3), and it uses Control-M Web as its interface.

### 14.2 Control-M SaaS

Control-M SaaS, generally available since 1 December 2020, is described by BMC as including "all the core Control-M functionality delivered as a service". BMC hosts and manages the Enterprise Manager and Server side. The customer's Agents stay on the customer's own machines and connect outwards to the SaaS service. BMC's Agent management page says Agents connected to SaaS Control-M/Servers "communicate via an HTTPS protocol (port 443)", and that organisations that block internet access must allow outgoing access to `*.controlm.com` on port 443 and `*.amazonaws.com` on port 443, or to the specific addresses listed by an API command.

BMC updates the SaaS service itself. Its introduction says that customers are notified of updates with an expected downtime period, and that "You do not need to perform any action during this time." A BMC blog post of October 2025 says Control-M SaaS moved to a quarterly release cadence.

### 14.3 The Differences

| Question | Self-hosted Control-M | Control-M SaaS |
| --- | --- | --- |
| Who runs the Enterprise Manager and Servers? | The customer, on its own machines or cloud servers. | BMC, as a managed service. |
| Where do the Agents run? | On the customer's machines. | On the customer's machines, connecting outwards over HTTPS on port 443. |
| Upgrades | The customer plans and performs upgrades, for example to 9.0.27. | BMC updates the service; customers are told of planned update windows. |
| High availability and disaster recovery | The customer designs and maintains them. Version 9.0.27 adds a disaster recovery site installation option. | BMC's datasheet says high availability and disaster recovery are built in and managed by BMC. |
| Interface | Control-M Web in version 9.0.27; the desktop client and Configuration Manager are withdrawn. | A web interface. |
| Mainframe | Control-M for z/OS is part of the self-hosted family. | BMC's overview of Control-M SaaS listed mainframe support as something to be considered in the future, and BMC documents connecting self-hosted Servers, including Control-M for z/OS, through Unified View. |
| Terminology | Older terms such as order, condition, control resource, quantitative resource, and On/Do action are still found in older documentation. | Run, event, lock resource, resource pool, and If-Action. |

The terminology row comes from BMC's "About BMC Control-M SaaS" page, which lists these changes: "Order > Run", "Condition > Event", "Control Resource > Lock Resource", "Quantitative Resource > Resource Pool", and "On-Do Action > If-Action". The same page, under notes for existing Control-M users, lists some functions that were different or still planned for SaaS, such as archiving, advanced service level agreement management, and forecasting. Because SaaS is updated regularly, a site should check the current SaaS documentation before relying on that list.

### 14.4 Unified View: Running Both

BMC also offers a hybrid mode. Its documentation says: "Unified View is a hybrid mode of Control-M SaaS that enables you to combine the functionality of Control-M SaaS and Self-Hosted and view and manage self-hosted Control-M/Servers. Control-M SaaS Unified View eliminates the need to maintain a self-hosted Control-M/EM and its database." A BMC technical note explains that self-hosted Control-M/Servers are disconnected from their own Enterprise Manager and connected to the SaaS Enterprise Manager instead. BMC gives two reasons organisations choose this: critical workflows must stay on the self-hosted system, or some self-hosted features are not yet in SaaS. Version 9.0.22 added support for connecting a self-hosted Control-M/Server on Windows to Unified View, and for self-hosted Control-M/Server high availability in Unified View.

```mermaid
flowchart LR
    subgraph SH["Self-hosted Control-M"]
        direction TB
        SHEM["Enterprise Manager<br/>run by the customer"]
        SHS1["Control-M/Server"]
        SHS2["Control-M for z/OS"]
        SHA["Agents and Remote Hosts<br/>on customer machines"]
        SHEM --> SHS1
        SHEM --> SHS2
        SHS1 --> SHA
        SHS2 --> SHA
    end

    subgraph SAAS["Control-M SaaS"]
        direction TB
        SEM["SaaS management layer<br/>run by BMC"]
        SS["SaaS Control-M/Servers<br/>run by BMC"]
        SA["Agents on customer machines<br/>outgoing HTTPS, port 443"]
        SEM --> SS --> SA
    end

    subgraph UV["Control-M SaaS Unified View"]
        direction TB
        UEM["SaaS management layer<br/>run by BMC"]
        US1["Self-hosted<br/>Control-M/Server"]
        US2["SaaS<br/>Control-M/Server"]
        UA["Agents on customer machines"]
        UEM --> US1
        UEM --> US2
        US1 --> UA
        US2 --> UA
    end

    SH ~~~ SAAS ~~~ UV
```

---

## 15. Sources

All pages were read on 24 December 2026.

### BMC Documentation: Architecture and Components

- Control-M Architecture (version 9.0.21 documentation): `https://documents.bmc.com/supportu/9.0.21/en-US/Documentation/Architecture.htm`
- Remote Hosts (version 9.0.20 client help): `https://documents.bmc.com/supportu/9.0.20/help/Main_help/en-US/79329.htm`
- Agentless Hosts (Control-M SaaS documentation): `https://documents.bmc.com/supportu/controlm-saas/en-US/Documentation/Agentless_Hosts.htm`
- Agent Management (Control-M SaaS documentation): `https://documents.bmc.com/supportu/controlm-saas/en-US/Documentation/Control-M_Agents.htm`

### BMC Documentation: Jobs, Folders, Scheduling, Events, and Monitoring

- Creating a Job (version 9.0.21 documentation): `https://documents.bmc.com/supportu/9.0.21/en-US/Documentation/Creating_a_Job.htm`
- Folders (version 9.0.21 client help): `https://documents.bmc.com/supportu/9.0.21/help/Main_help/en-US/86019.htm`
- SMART Folder parameters (version 9.0.21 client help): `https://documents.bmc.com/supportu/9.0.21/help/Main_help/en-US/2226.htm`
- Job Types (Control-M SaaS documentation): `https://documents.bmc.com/supportu/controlm-saas/en-US/Documentation/Job_types.htm`
- Actions (Control-M SaaS documentation): `https://documents.bmc.com/supportu/controlm-saas/en-US/Documentation/Job_actions.htm`
- Scheduling (Control-M SaaS documentation): `https://documents.bmc.com/supportu/controlm-saas/en-US/Documentation/Job_scheduling.htm`
- Prerequisites (version 9.0.21 documentation): `https://documents.bmc.com/supportu/9.0.21.000/en-US/Documentation/Job_prerequisites.htm`
- Control resources (version 9.0.21 client help): `https://documents.bmc.com/supportu/9.0.21/help/Main_help/en-US/2704.htm`
- Events (Control-M SaaS documentation): `https://documents.bmc.com/supportu/controlm-saas/en-US/Documentation/Events.htm`
- Monitoring (Control-M SaaS documentation): `https://documents.bmc.com/supportu/controlm-saas/en-US/Documentation/Monitoring.htm`
- Viewpoints (Control-M SaaS documentation): `https://documents.bmc.com/supportu/controlm-saas/en-US/Documentation/Viewpoints.htm`
- Introduction to Control-M SaaS: `https://documents.bmc.com/supportu/controlm-saas/en-US/Documentation/Introduction_to.htm`

### BMC Documentation: Jobs as Code

- Control-M Automation API introduction: `https://documents.bmc.com/supportu/controlm-saas/en-US/Documentation/API_Intro.htm`
- Creating Your First Job Flow (Automation API tutorial): `https://documents.bmc.com/supportu/controlm-saas/en-US/Documentation/API_Tutorials_Creating_Your_First_Job_Flow.htm`
- Folders and Flows (Automation API code reference): `https://documents.bmc.com/supportu/controlm-saas/en-US/Documentation/API_CodeRef_Folder.htm`
- Job Properties (Automation API code reference): `https://documents.bmc.com/supportu/controlm-saas/en-US/Documentation/API_CodeRef_JobProperties.htm`
- Control-M Automation API code reference overview: `https://docs.bmc.com/xwiki/bin/view/Control-M-Orchestration/Control-M/workloadautomation/Control-M-Automation-API/ctmapi921/Code-Reference/`
- Control-M Python Client documentation: `https://controlm.github.io/ctm-python-client/index.html`, including Getting Started (`notebooks/hello.html`), Folders (`notebooks/folders.html`), Job types (`notebooks/jobtypes.html`), and Job and Folder Properties (`notebooks/jobproperties.html`).
- Control-M Workbench repository: `https://github.com/controlm/workbench`

### BMC Documentation: Results, Logs, Output, and Managed File Transfer (added in Version 2)

- Run Service (Control-M SaaS Automation API), including `run`, `run order`, `run status`, `run jobs:status::get`, `run job:status::get`, `run job:output::get`, `run job:log::get` and `run job::waitingInfo`: `https://documents.bmc.com/supportu/controlm-saas/en-US/Documentation/API_Services_RunService.htm`
- Deploy Service (Control-M SaaS Automation API), including `deploy`: `https://documents.bmc.com/supportu/controlm-saas/en-US/Documentation/API_Services_DeployService.htm`
- Control-M Automation API Guidelines, including command line return codes, REST calls and authentication tokens: `https://documents.bmc.com/supportu/controlm-saas/en-US/Documentation/Automation_API_Guidelines.htm`
- Creating Your First Job Flow (Automation API tutorial), source of the sample run, status and output responses: `https://documents.bmc.com/supportu/controlm-saas/en-US/Documentation/API_Tutorials_Creating_Your_First_Job_Flow.htm`
- Control-M Managed File Transfer: `https://documents.bmc.com/supportu/controlm-saas/en-US/Documentation/Managed_File_Transfer.htm`
- File Transfer Job, including Control-M for MFT job statuses: `https://documents.bmc.com/supportu/controlm-saas/en-US/Documentation/File_Transfer_Job.htm`
- File Transfer Monitoring: `https://documents.bmc.com/supportu/controlm-saas/en-US/Documentation/MFT_Dashboard.htm`
- File Transfer Job (Automation API code reference): `https://documents.bmc.com/supportu/controlm-saas/en-US/Documentation/API_CodeRef_JobTypes_FileTransfer.htm`
- File Transfer Connection Profiles (Automation API code reference), including SFTP and local profiles: `https://documents.bmc.com/supportu/controlm-saas/en-US/Documentation/API_CodeRef_ConnectionProfiles_FileTransfer.htm`
- Control-M Python Client, Monitoring Flows, source of the sample failed-job log and output: `https://controlm.github.io/ctm-python-client/notebooks/monitoring.html`
- Control-M Python Client, Run On Demand: `https://controlm.github.io/ctm-python-client/notebooks/run_ondemand.html`
- Control-M Python Client, Connection Profiles: `https://controlm.github.io/ctm-python-client/notebooks/connectionprofiles.html`
- Control-M Python Client, Job types, including JobFileTransfer: `https://controlm.github.io/ctm-python-client/notebooks/jobtypes.html`

### BMC Documentation: Releases

- Control-M/Server for UNIX and Microsoft Windows, all versions and release dates: `https://webapps.bmc.com/support/faces/az/prodallversions.jsp?seqid=122988`
- Control-M 9.0.20 releases: `https://docs.bmc.com/xwiki/bin/view/Control-M-Orchestration/Control-M/ctm9020/`
- Control-M 9.0.21 releases: `https://docs.bmc.com/xwiki/bin/view/Control-M-Orchestration/Control-M/ctm9021/`
- What's New in Control-M 9.0.21: `https://docs.bmc.com/xwiki/bin/view/Control-M-Orchestration/Control-M/ctm9021/Control-M-9-0-21-Release-Notes/What-s-New-in-Control-M-9-0-21/`
- Control-M 9.0.22 releases: `https://docs.bmc.com/xwiki/bin/view/Control-M-Orchestration/Control-M/ctm9022/`
- What's New in Control-M 9.0.22: `https://docs.bmc.com/xwiki/bin/view/Control-M-Orchestration/Control-M/ctm9022/Control-M-9-0-22-Release-Notes/What-s-New/`
- Control-M 9.0.27 releases: `https://docs.bmc.com/xwiki/bin/view/Control-M-Orchestration/Control-M/ctm9027/`
- What's New in Control-M 9.0.27: `https://docs.bmc.com/xwiki/bin/view/Control-M-Orchestration/Control-M/ctm9027/Control-M-9-0-27-Release-Notes/What-s-New/`
- What's Changed in Control-M 9.0.27: `https://docs.bmc.com/xwiki/bin/view/Control-M-Orchestration/Control-M/ctm9027/Control-M-9-0-27-Release-Notes/What-s-Changed/`
- What's new in version 9.0.18.200: `https://docs.bmc.com/xwiki/bin/view/Control-M-Orchestration/Control-M/ctm9018/Control-M-Version-9-0-18-200-Release-Notes/What-s-new-in-version-9-0-18-200/`
- About BMC Control-M SaaS: `https://docs.bmc.com/xwiki/bin/view/Control-M-Orchestration/ctmsaas/About-BMC-Control-M-SaaS/`

### BMC Publications, Filings, and Customer Stories

- BMC Software, "A Brief History of BMC Control-M" infographic, copyright 2012: `https://secure.toolkitfiles.co.uk/clients/25460/sitedata/Datasheets/bmc-controlm-history-infog.pdf`
- BMC Software, "Digital Business Automation Transformation" white paper: `https://documents.bmc.com/products/documents/11/34/511134/511134.pdf`
- BMC Software, tender offer filing for New Dimension Software Ltd, including the press release of 8 March 1999: `https://www.sec.gov/Archives/edgar/data/835729/000095012999000923/0000950129-99-000923-index.html`
- BMC Software, Form 10-K annual report, April 1999 acquisition of New Dimension: `https://companiesmarketcap.com/bmc-software/sec-reports-10k/0000950129-01-501355/`
- BMC Software, "Implementing Control-M SaaS Unified View" technical note: `https://documents.bmc.com/products/documents/90/46/549046/549046.pdf`
- BMC Software, datasheet on moving to Control-M SaaS: `https://documents.bmc.com/products/documents/79/67/557967/557967.pdf`
- BMC Software blog, "Control-M SaaS Release - October 2025": `https://www.bmc.com/blogs/bmc-helix-control-m-the-journey-starts-today/`
- BMC Software, Control-M product page: `https://www.bmc.com/it-solutions/control-m.html`
- BMC Software customer story, ANZ Bank: `https://www.bmc.com/customers/anz-bank.html`
- BMC Software customer story, Bank of East Asia: `https://www.bmc.com/customers/bank-of-east-asia.html`

### Other Sources

- Wikipedia, "BMC Control-M", used only to confirm that Control-M came to BMC through the 1999 acquisition of New Dimension Software: `https://en.wikipedia.org/wiki/BMC_Control-M`
