# Putting an App Deck on a cloud host

Choose one of the five App Decks, put it on a cloud host, and people open a link, log in and use it with only a browser.
Java runs on the host. This guide uses **DPaint** as its example, and then says [what differs for the others](#5-what-differs-for-each-app-deck).

- [Before you start](#before-you-start)
- [1. Try it on your own computer](#1-try-it-on-your-own-computer)
- [2. Railway](#2-railway)
- [3. AWS](#3-aws)
- [4. Any other cloud, such as Azure](#4-any-other-cloud-such-as-azure)
- [5. What differs for each App Deck](#5-what-differs-for-each-app-deck)
- [6. The settings](#6-the-settings)
- [7. Users, limits and the health check](#7-users-limits-and-the-health-check)

**What has been tested.** Part 1, the container, and the shape of the AWS setup (Caddy with HTTPS in front, the password in a file,
backing up and restoring) were run on a Linux computer on 29 December 2026. **Nobody has tried Railway or AWS yet**, and
Part 4 isn't tested at all. The steps for Railway, AWS and Azure come from each host's official documentation, read on
**29 December 2026** and linked beside the steps. Their screens change, so a button may have moved.

## Before you start

- **One container image has all five App Decks.** A setting, `DFRAMEWORK_APP_DECK`, says which one it runs. To host two, run two
  services, each with its own web address and its own storage.
- **Run one copy of each service, never more.** People's logins, their screens, DPaint's pictures and Office's documents and workbooks are in that copy's memory, so a second copy
  wouldn't know them. A second copy that's given the same storage refuses to start, and says why.
- **It always asks for a login**, and won't start without an owner's name and password.
- **It needs storage that lasts**, in all five App Decks, as the users and their passwords are kept there. Without it, it refuses to start and says why.
- **Everyone's work is sent to your server.** The login page says so. Whoever runs the server can read what's kept on it, so tell people that,
  and don't put real customers in Tracker Three without thinking about it first.
- **Export isn't offered on a host.** To give someone a copy of an App Deck, export it from Master Studio.
- **On your own computer nothing changes.** Hosted mode is only on when it's asked for, as this container does.

### How much memory

Measured in the container on 29 December 2026, in MB, with the made-up sample data:

| App Deck | At rest | One person | More at once | Start with | `DFRAMEWORK_MEMORY_MB` |
|---|---|---|---|---|---|
| Tracker Three | 131 | 160 | 177 with 10 more, each making 3 reports | 512 MB | `256` |
| DScribbler | 64 | 69 | 73 with 10 more windows | 512 MB | `256` |
| DVisualiser | 89 | 105 | 126 with 10 more | 512 MB | `256` |
| DPaint | 67 | 128 | 456 with 6 more, each painting on 4 layers of 1920 × 1080 | **1 GB** | `512` |
| Office | 103 | 241 with a 116-page document | 320 with eight of them, each made into a PDF | **1 GB** | `512` |

DNumeri was measured on 30 December on a computer, not in the container, with the same settings for Java: 267 MB with a workbook of 100,000 filled cells, and 441 MB with eight of them, each saved.

`DFRAMEWORK_MEMORY_MB` is the most that Java may use for people's work, and Java needs about 100 to 150 MB besides. So give the
container about twice that setting. For larger pictures or more people in DPaint, use 2 GB and `1400`.

## 1. Try it on your own computer

You need [Docker](https://docs.docker.com/engine/install/) and about 5 GB of free disk. All of this is at the command line on **your computer**.

1. Get a fresh copy, and build the image. It has Node and Java inside, so you need neither. The first time takes some minutes.

   ```sh
   git clone https://github.com/dalixinc/dframework.git
   cd dframework
   docker build --tag image7-app-decks .
   ```

2. Type a password for the owner, at least 8 characters, then press <kbd>Enter</kbd>. It isn't shown.

   ```sh
   read -rs DFRAMEWORK_OWNER_PASSWORD && export DFRAMEWORK_OWNER_PASSWORD
   ```

3. Start DPaint. `--volume` gives it storage that lasts, called `dpaint-try`.

   ```sh
   docker run --detach --name dpaint-try --publish 127.0.0.1:8080:8080 --volume dpaint-try:/data \
     --env DFRAMEWORK_APP_DECK=dpaint \
     --env DFRAMEWORK_ADDRESSES=localhost \
     --env DFRAMEWORK_OWNER_NAME=dana \
     --env DFRAMEWORK_OWNER_PASSWORD \
     image7-app-decks
   docker logs dpaint-try
   ```

   The log says it's hosted on port 8080, or what's wrong with the settings.

4. In a browser on this computer, open <http://localhost:8080/>. Log in as `dana`, with the password from step 2, and paint something.
5. Stop it, and remove it with its storage:

   ```sh
   docker rm --force dpaint-try
   docker volume rm dpaint-try
   ```

`localhost` is the only address that works without HTTPS. To check the image as the project does, for all five App Decks, run
`./container/check.sh image7-app-decks`. It takes about a minute, and removes everything it makes.

## 2. Railway

Railway builds the image from GitHub, runs it, and gives it a web address with HTTPS. This is the simplest of the two.

**What can cost money.** The [Hobby plan](https://docs.railway.com/pricing/plans) is $5 a month and includes $5 of use. Use is charged by the minute: memory at $10
for each GB in use for a month, a processor at $20 for each one kept busy for a month, storage at $0.15 for each GB for a month, and $0.05 for each GB sent out. Building is free. DPaint, mostly idle, uses about 0.1 GB.
The Free plan gives a service only 0.5 GB of memory, which is too little for DPaint.

### Set a limit first

1. On **railway.com**, sign in and open the **Usage** page of your workspace. Press **Set Usage Limits**
   ([Railway's guide](https://docs.railway.com/pricing/cost-control)).
2. Set a **Custom email alert**, which only tells you, and a **Hard limit**. At the hard limit Railway **takes your services offline**.

### Put DPaint on it

All of these are on **railway.com**.

1. Make a new project, choose the **GitHub repo** option, link your GitHub account if it asks, and choose `dframework`
   ([quick start](https://docs.railway.com/quick-start)). Railway finds the `Dockerfile` by itself
   ([Dockerfiles](https://docs.railway.com/builds/dockerfiles)). The first deployment will fail, as it has no settings yet. That's expected.
2. Open the service's **Settings**. Under **Networking › Public Networking**, press **Generate Domain**. If it asks for a port, it's `8080`
   ([domains](https://docs.railway.com/networking/domains)).
3. Add a **volume** to the service, with the mount path `/data` ([volumes](https://docs.railway.com/guides/volumes)).
4. Open the service's **Variables**, then the **RAW Editor**, and paste these, with your own name for the owner
   ([variables](https://docs.railway.com/variables)):

   ```
   DFRAMEWORK_APP_DECK=dpaint
   DFRAMEWORK_ADDRESSES=${{RAILWAY_PUBLIC_DOMAIN}}
   DFRAMEWORK_OWNER_NAME=dana
   DFRAMEWORK_MEMORY_MB=512
   DFRAMEWORK_VISITOR_HEADER=X-Real-IP
   PORT=8080
   RAILWAY_RUN_UID=0
   RAILWAY_DEPLOYMENT_DRAINING_SECONDS=30
   ```

   - `DFRAMEWORK_VISITOR_HEADER` is where Railway puts each visitor's address ([edge networking](https://docs.railway.com/networking/edge-networking)).
   - `RAILWAY_RUN_UID=0` is needed because Railway gives volumes to root. The container starts as root only to hand the folder to its ordinary user, and becomes that user before Java starts.
   - The last one gives DPaint 30 seconds to finish what it's doing when it's told to stop.
5. Press **New Variable** and add `DFRAMEWORK_OWNER_PASSWORD`, with at least 8 characters. Then open its three-dot menu and
   choose **Seal**, so that nobody can read it on the page again.
6. In **Settings**, under **Deploy**, add an **HTTP** health check with the path `/health`
   ([health checks](https://docs.railway.com/deployments/healthchecks)). Leave **Serverless** off, as sleeping loses the
   pictures and logins in memory, and leave the number of replicas at one.
7. Review the waiting changes and deploy them. When it's active, open the address from step 2 and log in.

If it fails, open the deployment's logs. DPaint says there what's wrong with the settings.

### Afterwards

- **Updating.** Railway deploys again each time the branch it's connected to changes. **Settings** is where to choose the branch, turn that off, or have it wait
  until GitHub's checks pass ([autodeploys](https://docs.railway.com/deployments/github-autodeploys)). Each update **has a short break**, even with a health
  check, because a volume can only be used by one copy, and a service with a volume **can't have replicas**
  ([volumes reference](https://docs.railway.com/reference/volumes)). Tell people first: DPaint's pictures that aren't saved are lost, and everyone logs in again.
- **Backing up.** Open the service's **Backups** tab to make one now, or to have them daily, weekly or monthly, and to restore one
  ([backups](https://docs.railway.com/volumes/backups)). **Wiping or deleting the volume deletes its backups too**, so for Tracker Three
  and DScribbler download a copy as well: `railway volume files download`, at the command line on your computer.
- **Your own web address.** **Settings › Networking › Custom Domain**. Then add it to `DFRAMEWORK_ADDRESSES`, with a comma between the two.
- **Removing it, and stopping the charges.** Project **Settings › Danger › Delete Project** removes the service and its volume
  ([deleting](https://docs.railway.com/projects)). Download anything you want first. The plan's own $5 goes on until you cancel the plan.

## 3. AWS

### Which AWS service, and why

**App Runner** is [closed to new customers](https://docs.aws.amazon.com/apprunner/latest/dg/what-is-apprunner.html).

**Amazon ECS Express Mode isn't safe for any of the five App Decks**, though it's the simplest to start:

- It [always updates with a canary deployment](https://docs.aws.amazon.com/AmazonECS/latest/developerguide/express-service-work.html), and that can't be changed. The
  old and new copies run together, and visitors are shared between them. People's logins and DPaint's pictures are in only one of the two.
- Both copies would use the same database, notes and users. The App Decks refuse that, so the new copy wouldn't start and **every update would fail**.
- Setting the most copies to one doesn't help, as this happens during each update.
- Its lasting storage would be [Amazon EFS](https://docs.aws.amazon.com/AmazonECS/latest/developerguide/efs-volumes.html), which is network storage.
  [SQLite advises against that](https://www.sqlite.org/useovernet.html): locks and writes over a network can go wrong and damage the database, and Tracker Three keeps its calls in SQLite.

**So use one Amazon EC2 computer, for all four.** It has its own disk, not network storage. It runs one copy of each App Deck, and an update stops the old one before
it starts the new one. The image is kept in Amazon ECR. A small web server, [Caddy](https://caddyserver.com/docs/quick-starts/reverse-proxy),
is in front and gets the HTTPS certificates by itself. You also look after the computer: see [Afterwards](#afterwards-1).

You need a **domain name**, such as `example.com`, that you can add records to. A certificate can't be had without one.

**What can cost money:** the EC2 computer for as long as it runs, its disk even while it's stopped, its
[public address](https://docs.aws.amazon.com/AWSEC2/latest/UserGuide/elastic-ip-addresses-eip.html) whether or not it's in use, the images in ECR, each snapshot, and traffic out.
Prices differ between regions: the [AWS Pricing Calculator](https://calculator.aws/) gives yours. Standard parameters in Parameter Store and Session Manager have no extra charge.

### Set an alert first

On the **AWS website**, in **Billing and Cost Management**, choose **Budgets** and make a monthly cost budget with an email alert
([AWS Budgets](https://docs.aws.amazon.com/cost-management/latest/userguide/budgets-managing-costs.html)). It only tells you, and its figures can be hours old. **It doesn't stop anything.**

### A. Put the image in Amazon ECR

1. On the **AWS website**, choose your region at the top, and use the same one throughout. Open **Amazon ECR › Private repositories** and press **Create repository**. Call it
   `image7-app-decks` ([creating a repository](https://docs.aws.amazon.com/AmazonECR/latest/userguide/repository-create.html)). Note its address, such as
   `111122223333.dkr.ecr.eu-west-2.amazonaws.com/image7-app-decks`.
2. On **your computer**, [install the AWS command line](https://docs.aws.amazon.com/cli/latest/userguide/getting-started-install.html) and sign in to it, as someone
   who may push to ECR (the policy `AmazonEC2ContainerRegistryPowerUser` allows it).
3. On **your computer**, in the `dframework` folder, with your own two values in the first two lines
   ([pushing an image](https://docs.aws.amazon.com/AmazonECR/latest/userguide/docker-push-ecr-image.html)). An ordinary EC2 computer has an Intel or AMD processor, so if yours is an ARM one, such as a newer Mac, keep `--platform`:

   ```sh
   region=eu-west-2
   registry=111122223333.dkr.ecr.$region.amazonaws.com
   version=$(sed -n 's/^version=//p' gradle.properties)
   docker build --platform linux/amd64 --tag $registry/image7-app-decks:$version .
   aws ecr get-login-password --region $region | docker login --username AWS --password-stdin $registry
   docker push $registry/image7-app-decks:$version
   ```

### B. Store the password, and let the computer read it

On the **AWS website**:

1. **Systems Manager › Parameter Store › Create parameter**. Name `/app-decks/owner-password`, tier **Standard**, type **SecureString**, and the
   owner's password, at least 8 characters, as the value ([creating a parameter](https://docs.aws.amazon.com/systems-manager/latest/userguide/parameter-create-console.html)).
2. **IAM › Roles › Create role**, for the AWS service **EC2**. Give it these two policies and nothing else, and call it `app-decks`
   ([roles for EC2](https://docs.aws.amazon.com/AWSEC2/latest/UserGuide/iam-roles-for-amazon-ec2.html)):
   - `AmazonEC2ContainerRegistryPullOnly`, to fetch the image;
   - `AmazonSSMManagedInstanceCore`, so that you can open a command line on it from the website, with no open port and no key. It also
     [lets the computer read parameters](https://docs.aws.amazon.com/aws-managed-policy/latest/reference/AmazonSSMManagedInstanceCore.html), any of them, so don't keep other secrets in the same account's Parameter Store.

### C. Make the computer

On the **AWS website**, **EC2 › Launch instance** ([launching](https://docs.aws.amazon.com/AWSEC2/latest/UserGuide/ec2-launch-instance-wizard.html)):

1. Name `app-decks`, image **Amazon Linux 2023**, 64-bit (x86). Type `t3.small` (2 GB) for one App Deck, or `t3.medium` (4 GB) for all four.
2. Key pair: **Proceed without a key pair**. You'll connect through Session Manager.
3. Network: allow **HTTP** and **HTTPS** from anywhere. Don't allow SSH, nor port 8080.
4. Storage: 20 GB, encrypted (in the **Advanced** view).
5. **Advanced details**: IAM instance profile `app-decks`. Set **Metadata response hop limit** to `1`, so that the containers can't use the computer's role.
6. Launch it. Then **EC2 › Elastic IPs**: allocate one, and associate it with this computer, so that its address stays the same.
7. Where **your domain name** is managed, add an **A** record, such as `paint.example.com`, with that address.

### D. Start DPaint

1. On the **AWS website**, in **EC2 › Instances**, select it, then **Connect › Session Manager › Connect**
   ([Session Manager](https://docs.aws.amazon.com/AWSEC2/latest/UserGuide/connect-with-systems-manager-session-manager.html)). It may take a few minutes to be ready. The rest of
   this part is typed there, at the command line on the **EC2 computer**.
2. Install Docker, and make a folder for the settings:

   ```sh
   sudo -i
   dnf install -y docker
   systemctl enable --now docker
   docker network create app-decks
   mkdir -m 700 -p /etc/app-decks
   ```

3. Fetch the password into a file that only the App Deck's user (10001) can read. Use your region:

   ```sh
   umask 077
   aws ssm get-parameter --region eu-west-2 --name /app-decks/owner-password --with-decryption \
     --query Parameter.Value --output text > /etc/app-decks/owner-password
   chown 10001 /etc/app-decks/owner-password
   chmod 400 /etc/app-decks/owner-password
   ```

4. Write the script that starts it, and updates it later. Change the first four values to your own:

   ```sh
   cat > /etc/app-decks/dpaint.sh <<'END'
   #!/bin/sh
   # Starts this version of the App Deck, in place of the one that's running: /etc/app-decks/dpaint.sh 4.4.53
   set -eu
   region=eu-west-2
   registry=111122223333.dkr.ecr.$region.amazonaws.com
   address=paint.example.com
   owner=dana
   deck=dpaint
   memory=512

   image=$registry/image7-app-decks:${1:?Which version?}
   aws ecr get-login-password --region $region | docker login --username AWS --password-stdin $registry
   docker pull "$image"
   docker stop --time 30 $deck 2>/dev/null || true   # the old copy goes before the new one starts
   docker rm $deck 2>/dev/null || true
   docker run --detach --name $deck --network app-decks --restart unless-stopped \
     --memory $((memory * 2))m --volume $deck:/data \
     --volume /etc/app-decks/owner-password:/run/owner-password:ro \
     --env DFRAMEWORK_APP_DECK=$deck --env DFRAMEWORK_ADDRESSES=$address --env DFRAMEWORK_MEMORY_MB=$memory \
     --env DFRAMEWORK_OWNER_NAME=$owner --env DFRAMEWORK_OWNER_PASSWORD_FILE=/run/owner-password \
     "$image"
   sleep 5
   docker logs $deck
   END
   chmod 700 /etc/app-decks/dpaint.sh
   /etc/app-decks/dpaint.sh 4.4.53
   ```

5. Put Caddy in front, with your address. It gets the certificate, sends `http` to `https`, and tells DPaint each visitor's own address:

   ```sh
   umask 022
   cat > /etc/app-decks/Caddyfile <<'END'
   paint.example.com {
       reverse_proxy dpaint:8080
   }
   END
   docker run --detach --name caddy --network app-decks --restart unless-stopped \
     --publish 80:80 --publish 443:443 \
     --volume /etc/app-decks/Caddyfile:/etc/caddy/Caddyfile:ro --volume caddy:/data caddy:2
   ```

6. In **your browser**, open `https://paint.example.com/` and log in.

DPaint has no port of its own open to the outside, so nobody can go round Caddy. Both start again by themselves if the computer restarts.

### Afterwards

- **Updating.** Repeat step A3 on your computer, then run `/etc/app-decks/dpaint.sh` with the new version on the EC2 computer, after `sudo -i`. There's a
  break of a few seconds, everyone logs in again, and DPaint's pictures that aren't saved are lost. If the new one doesn't start, run the script with the old version.
- **Looking after the computer.** Every month or so, on the EC2 computer: `dnf upgrade -y`, then `docker pull caddy:2`, remove Caddy with
  `docker rm --force caddy` and repeat step D5's last command, then `reboot`. `docker image prune --all` clears old images when the disk fills.
- **Another App Deck.** Copy the script under another name and change `address`, `deck` and `memory`. Add a record for its address, and
  a block for it in the Caddyfile, then `docker restart caddy`.
- **Backing up.** The simplest is a [snapshot](https://docs.aws.amazon.com/ebs/latest/userguide/ebs-create-snapshot.html) of the whole disk: on the **AWS website**,
  **EC2 › Snapshots › Create snapshot**. Stop the App Decks first (`docker stop tracker-three dscribbler`), and start them again (`docker start …`) once it has begun. Or
  back up [one App Deck's storage](#backing-up-and-restoring-one-app-deck). To restore a snapshot,
  [make a volume from it](https://docs.aws.amazon.com/ebs/latest/userguide/ebs-restoring-volume.html) and put it in place of the computer's disk.
- **Removing everything, and stopping the charges.** On the **AWS website**, in the same region: **EC2 › Instances › Terminate**, which
  [stops the computer's charges](https://docs.aws.amazon.com/AWSEC2/latest/UserGuide/terminating-instances.html) and, unless you changed that, deletes its disk **with everyone's work**. Then release the **Elastic IP**, delete any
  **Volumes** and **Snapshots** left, the **ECR** repository, the parameter, the role, the security group and the budget. Remove the A record. Look at the bill the next day.

### Backing up and restoring one App Deck

At the command line on the computer where the container runs, as root, with Tracker Three as the example. Take the image's whole name from `docker images`.

```sh
image=…/image7-app-decks:4.4.53
docker stop tracker-three
docker run --rm --user 0 --entrypoint tar --volume tracker-three:/data:ro --volume "$PWD":/backup $image \
  -czf /backup/tracker-three.tgz -C /data .
docker start tracker-three
```

Keep `tracker-three.tgz` somewhere else, and keep it safe: it has the users in it, with their passwords as hashes, and all the work. To restore it, over what's there:

```sh
docker stop tracker-three
docker run --rm --user 0 --entrypoint sh --volume tracker-three:/data --volume "$PWD":/backup:ro $image \
  -c 'rm -rf /data/tracker-three && tar -xzpf /backup/tracker-three.tgz -C /data'
docker start tracker-three
```

## 4. Any other cloud, such as Azure

**This part is not tested.** Any host will do that provides all of these:

| What | How the App Decks use it |
|---|---|
| A way to run a container | The image from this repository's `Dockerfile` |
| **Exactly one copy**, and the old one stopped before the new one starts | See [Before you start](#before-you-start). A host that runs both together during an update won't work |
| Lasting storage, attached at `/data` | It has to be a disk, not network storage, for Tracker Three. If it belongs to root, start the container as user `0`: it gives the folder to its ordinary user first |
| A port | It listens on `PORT`, or 8080 |
| Settings, as environment variables | [The settings](#6-the-settings) |
| A safe place for the password | As a variable, or a file named by `DFRAMEWORK_OWNER_PASSWORD_FILE` |
| HTTPS, in front | It must pass on the `Host` name, set `X-Forwarded-Proto`, and put the visitor's address last in `X-Forwarded-For`, or in a header of its own that a visitor can't set. Nobody may reach the container without going through it |
| A health check | `GET /health` |
| Enough memory | [How much memory](#how-much-memory) |

**On Azure**, the matching services are:

| For | Azure |
|---|---|
| The image | [Azure Container Registry](https://learn.microsoft.com/en-us/azure/container-registry/container-registry-get-started-docker-cli) |
| Running it | One [Linux virtual machine](https://learn.microsoft.com/en-us/azure/virtual-machines/linux/quick-create-portal) with Docker and Caddy, as on AWS |
| Storage and backups | Its managed disk, and [snapshots](https://learn.microsoft.com/en-us/azure/virtual-machines/snapshot-copy-managed-disk) |
| The password | [Azure Key Vault](https://learn.microsoft.com/en-us/azure/key-vault/general/tutorial-net-virtual-machine) |
| A spending alert | [Budgets, in Cost Management](https://learn.microsoft.com/en-us/azure/cost-management-billing/costs/tutorial-acm-create-budgets). It tells you, and stops nothing |

**Azure Container Apps** is simpler, but it has the same trouble as ECS Express Mode: it
[keeps the old copy running until the new one is ready](https://learn.microsoft.com/en-us/azure/container-apps/revisions), so the new one would refuse to start, and its lasting storage is a
[network share](https://learn.microsoft.com/en-us/azure/container-apps/storage-mounts).

**What can cost money** is the virtual machine while it's allocated, its disk, its public address, the registry, snapshots and traffic out. Deleting the **resource group** that holds them all
stops the charges, and deletes everyone's work.

## 5. What differs for each App Deck

| | DPaint | DVisualiser | DScribbler | Tracker Three | Office |
|---|---|---|---|---|---|
| `DFRAMEWORK_APP_DECK` | `dpaint` | `dvisualiser` | `dscribbler` | `tracker-three` | `office` |
| Memory, and `DFRAMEWORK_MEMORY_MB` | 1 GB, `512` | 512 MB, `256` | 512 MB, `256` | 512 MB, `256` | 1 GB, `512` |
| Who can log in | The owner, and those they add | The owner, and those they add | **Only the owner** | Tracker Three's own users | The owner, and those they add |
| What lasts, in `/data` | Its users | Its users | Its users, and the notes | The database, with its users and calls, and its settings | Its users |
| What a restart or an update loses | **Every picture that isn't saved** | Equations that aren't saved | Nothing | Nothing that was saved | **Every document and workbook that isn't saved** |
| Back it up | If you've added many users | If you've added many users | **Yes** | **Yes** | If you've added many users |

- **DPaint keeps pictures only in memory.** A restart, an update, or being left for two hours (`DFRAMEWORK_IDLE_MINUTES`) loses what isn't saved. Save often: **Save** puts the picture on the person's own
  computer. The login page warns of this.
- **Office keeps open documents and workbooks only in memory**, as DPaint does its pictures, and the same things lose them. Each person can have twelve
  of each open at once. A key is seen once the server has answered, so choose a region near the people who'll use it. PDFs use the container's fonts:
  Liberation's in place of Arial, Times New Roman and Courier New, whose widths are the same.
- **DVisualiser keeps no equations or graphs on the server.** They're in the page, and in the files people save to their own computers.
- **DScribbler's notes are one person's**, so only the owner logs in. For two people, run two services.
- **Tracker Three starts with made-up calls and users.** The first user who can add others, `alex`, gets the name in `DFRAMEWORK_OWNER_NAME`, with the
  password in the settings. Nobody else can log in until that person gives them a password in **Admin › Add User**, or
  from **User List**. Set `TZ`, such as `TZ=Europe/London`, for the right times on calls: a container's clock is UTC otherwise.

## 6. The settings

All of them are environment variables. The first five have to be there. If any is missing or wrong, the App Deck doesn't start, and its log lists all of them at once.

| Setting | What it's for |
|---|---|
| `DFRAMEWORK_APP_DECK` | Which App Deck the container runs: `tracker-three`, `dscribbler`, `dvisualiser`, `dpaint` or `office` |
| `DFRAMEWORK_ADDRESSES` | The web addresses it answers, with commas between them, such as `paint.example.com`. It refuses any other |
| `DFRAMEWORK_OWNER_NAME` | The owner's user name |
| `DFRAMEWORK_OWNER_PASSWORD` or `DFRAMEWORK_OWNER_PASSWORD_FILE` | The owner's first password, or a file with it in. At least 8 characters |
| Storage at `/data` | Not a variable, but as necessary. `DFRAMEWORK_DATA` names another folder |
| `PORT` | The port it listens on. 8080 in the container |
| `DFRAMEWORK_VISITOR_HEADER` | Where the host puts the visitor's address. `X-Forwarded-For` if not given, and then only its last address is believed |
| `DFRAMEWORK_MOST_PEOPLE` | How many can be logged in at once: 20. The owner can always log in |
| `DFRAMEWORK_MOST_UPLOAD_MB` | The largest thing anyone can send: 25 MB |
| `DFRAMEWORK_IDLE_MINUTES` | How long someone can do nothing before they're logged out: 120 minutes |
| `DFRAMEWORK_MEMORY_MB` | The most memory for people's work: 512 MB in the container |
| `DFRAMEWORK_HOSTED` | `yes` turns hosted mode on. The container sets it. Without the container, set it yourself, with `PORT` and `DFRAMEWORK_DATA` |

## 7. Users, limits and the health check

- **The password in the settings is only used once**, when there's no owner with a password yet. After that, change it inside the App Deck: **Login** in the Outlook bar's **Admin** group, or
  Tracker Three's **Change Password**. Changing the setting does nothing then, but the setting has to stay.
- **If the owner of DPaint, DScribbler or DVisualiser forgets theirs**, stop it, delete `login.json` in its folder in the storage (such as `/data/dpaint/login.json`), and start it. The password in the
  settings works again. The other users are gone, and have to be added again. The notes stay.
- **When a limit is reached, it says so**: too many people at once, too large to send, or no memory left. When memory is nearly full, nothing new can be opened, but people can still save.
- **After five wrong passwords** a visitor waits, longer each time. Each visitor's waits are their own.
- **`/health` answers `OK`**, and nothing else, to anyone, at any address, with no login. Every other address needs the right web address.
