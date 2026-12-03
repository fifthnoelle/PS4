# **VM Creation & Setup Prerequisite**

Follow these steps to set up the base VirtualBox environment and clone the required microservice Virtual Machines.

## **1\. Base VM Installation**

* Create a new VirtualBox VM and install **Ubuntu Server 24.04 LTS**.  
* Network should be NAT not NAT Network  
* Record your administrative credentials (username and password) used during installation for SSH access.  
* Install OpenSSH Server (**sudo apt update && sudo apt install openssh-server \-y**), and ensure it is enabled and started using **sudo systemctl enable \--now ssh** (or **sudo service ssh start**) before creating linked clones.

## **2\. Network Configuration**

* Open VirtualBox Network Manager and create a NAT Network named **NatNetwork** with subnet 10.0.2.0/24.  
* Then go to **settings** and change Network to **NAT Network**  with the selected **NatNetwork** 

## **3\. Creating Linked Clones**

* Create five linked clones from the base VM with the following names: **vm-view**, **vm-auth**, **vm-enrollment**, **vm-grades**, and **vm-catalog**.  
* Ensure you select **Generate new MAC addresses for all network adapters** for each clone.

# **Port Mapping (Use as guide for copy paste)**

VirtualBox **NAT Network** (NatNetwork, 10.0.2.0/24)  
Backend gRPC 10.0.2.0/24

VM  
Username:\_\_\_  
Password:\_\_\_

| Service Node | VM Name | Internal IP (NatNetwork) | Host SSH Port | Service Port | PostgreSQL DB |
| :---- | :---- | :---- | :---- | :---- | :---- |
| **view-node** | vm-view | 10.0.2.\_ | \_\_\_\_ | HTTP :8080 | *None (Stateless UI)* |
| **auth-node** | vm-auth | 10.0.2.\_ | \_\_\_\_ | gRPC :9091 | auth\_db |
| **enrollment-node** | vm-enrollment | 10.0.2.\_ | \_\_\_\_ | gRPC :9092 | enrollment\_db |
| **grades-node** | vm-grades | 10.0.2.\_ | \_\_\_\_ | gRPC :9093 | grades\_db |
| **catalog-node** | vm-catalog | 10.0.2.\_ | \_\_\_\_ | gRPC :9095 | catalog\_db |

# 

# **Build, Port Forwarding & Redeployment**

Run these commands from the repository root (\~/Documents/GitHub/PS4) whenever code changes require rebuilding and re-uploading the JARs.

## **Build Executable JARs**

```
./gradlew clean bootJar
```

## **Configure NatNetwork Port Forwarding**

```
for rule in http-view ssh-view ssh-auth ssh-enroll ssh-grades ssh-catalog; do
  VBoxManage natnetwork modify --netname NatNetwork --port-forward-4 delete "$rule" 2>/dev/null || true
done
```

```
VBoxManage natnetwork modify --netname NatNetwork \
  --port-forward-4 "http-view:tcp:[127.0.0.1]:8080:[view-ip]:8080" \
  --port-forward-4 "ssh-view:tcp:[127.0.0.1]:<port>:[view-ip]:22" \
  --port-forward-4 "ssh-auth:tcp:[127.0.0.1]:<port>:[auth-ip]:22" \
  --port-forward-4 "ssh-enroll:tcp:[127.0.0.1]:<port>:[enroll-ip]:22" \
  --port-forward-4 "ssh-grades:tcp:[127.0.0.1]:<port>:[grades-ip]:22" \
  --port-forward-4 "ssh-catalog:tcp:[127.0.0.1]:<port>:[catalog-ip]:22"
```

## **Copy JARs to All 5 VMs via scp**

```
./gradlew clean bootJar
```

```
scp -P 2221 view-node/build/libs/*.jar <username>@127.0.0.1:~/view-node.jar
scp -P 2222 auth-node/build/libs/*.jar <username>@127.0.0.1:~/auth-node.jar
scp -P 2223 enrollment-node/build/libs/*.jar <username>@127.0.0.1:~/enrollment-node.jar
scp -P 2224 grades-node/build/libs/*.jar <username>@127.0.0.1:~/grades-node.jar
scp -P 2225 catalog-node/build/libs/*.jar <username>@127.0.0.1:~/catalog-node.jar
```

# 

# 

# 

# **Startup Sequence**

Use this sequence whenever the JARs are already deployed on the VMs.

## **Boot** 

```
VBoxManage startvm vm-view vm-auth vm-enrollment vm-grades vm-catalog --type headless
```

For checking

```
VBoxManage list runningvms
cat ~/.config/VirtualBox/*leases*
```

## 

## **Open 5 Terminal Tabs SSH**

* **vm-auth :**

```
ssh -p <ssh-port> <username>@127.0.0.1
```

```
ENROLLMENT_HOST=10.0.2.<enrollment-ip> java -jar ~/auth-node.jar
```


  

* **vm-catalog:**

```
ssh -p <ssh-port> <username>@127.0.0.1
```

```
ENROLLMENT_HOST=10.0.2.<enrollment-ip> java -jar ~/catalog-node.jar
```


  

* **vm-enrollment:**

```
ssh -p <ssh-port> <username>@127.0.0.1
```

```
CATALOG_HOST=10.0.2.<catalog-ip> java -jar ~/enrollment-node.jar
```

* **vm-grades:**

```
ssh -p <ssh-port> <username>@127.0.0.1
```

```
ENROLLMENT_HOST=10.0.2.<enrollment-ip> CATALOG_HOST=10.0.2.<catalog-ip> java -jar ~/grades-node.jar
```

## **view-node**

**vm-view :**

```
ssh -p <ssh-port> <username>@127.0.0.1
```

```
AUTH_HOST=10.0.2.<auth-ip> ENROLLMENT_HOST=10.0.2.<enrollment-ip> GRADES_HOST=10.0.2.<grades-ip> CATALOG_HOST=10.0.2.<catalog-ip> java -jar ~/view-node.jar
```

[**`http://localhost:8080`](http://localhost:8080)**  `- 127.0.0.1:8080  -> 10.0.2.?:8080 (vm-view)`

# **Database Seeding & Demo Data Guide (seed.http)**

## **Prerequisites**

* All **5 cluster VMs** (vm-view, vm-auth, vm-enrollment, vm-grades, vm-catalog) must be booted and running their respective JARs.  
* VirtualBox NatNetwork port forwarding must map 127.0.0.1:8080 to vm-view (10.0.2.9:8080).  
* Use **IntelliJ IDEA** (built-in HTTP Client) or **VS Code** (with the *REST Client* extension).

## **How to Run seed.http**

* **Open seed.http** in IntelliJ IDEA or VS Code on your host machine.  
* **Verify @host at line 1** is set to http\://localhost:8080.


**What it does**

* Register all 18 accounts in auth-node (with BCrypt-hashed passwords) and initialize profiles in enrollment-node.  
* Logs in as Admin 501 and saves the HttpOnly JWT session cookie in your IDE's HTTP client cookie jar, authorizing Steps 5–7.  
* Must run in order because sections reference existing room codes, subject codes, and faculty IDs.  
* Enlist **Danica Suizo (12210307)** in CCPROG1 (S11) and record a 4.0 grade for Danica, triggering the transactional outbox relay from grades-node to enrollment-node.

## 

## **Insert admin account to enter seed.http**

We need admin permissions to add to database

```
ssh -t -p <enrollment-port> <username>@127.0.0.1 "sudo -u postgres psql -d enrollment_db -c \"INSERT INTO admin (admin_id, archived, firstname, lastname) VALUES (501, false, 'Carlos', 'Mendoza');\""
```

## **Press play in order or play all requests**

## **Pre-Seeded Accounts Reference**

All seeded accounts share the password: **Password123\!**

### **Students (10)**

| ID Number | Full Name | Pre-Seeded State |
| :---- | :---- | :---- |
| 12210307 | Danica Suizo | Enlisted in CCPROG1 (S11), Grade 4.0 (Eligible for CCPROG2) |
| 12510945 | Jane Doe | Enlisted in CCPROG1 (S12), No grade yet (Blocked from CCPROG2) |
| 12210418 | Miguel Santos | Registered, no enlistments yet |
| 12210892 | Sofia Reyes | Registered, no enlistments yet |
| 12310154 | Gabriel Cruz | Registered, no enlistments yet |
| 12310673 | Camille Mendoza | Registered, no enlistments yet |
| 12410229 | Rafael Bautista | Registered, no enlistments yet |
| 12410581 | Alyssa Torres | Registered, no enlistments yet |
| 12510312 | Marco Villanueva | Registered, no enlistments yet |
| 12510764 | Patricia Lim | Registered, no enlistments yet |

### **Professors / Faculty (5)**

| ID Number | Full Name | Assigned Section(s) |
| :---- | :---- | :---- |
| 201 | Dr. Antonio Navarro | S11 (CCPROG1), S15 (CCINFOM) |
| 202 | Prof. Elena Castillo | S12 (CCPROG1) |
| 203 | Dr. Ricardo Morales | S13 (CCPROG2) |
| 204 | Prof. Clarissa Aquino | S14 (CCDSALG) |
| 205 | Dr. Benjamin Ramos | S16 (STDISCM) |

### **Admins (3)**

| ID Number | Full Name |
| :---- | :---- |
| 501 | Carlos Mendoza |
| 502 | Beatrice Gomez |
| 503 | Dominic Chua |

## **Resetting & Re-Seeding**

If you need a clean slate after testing, truncate all four PostgreSQL databases on the VMs from your host terminal, then re-run seed.http:

```sh
ssh -t -p <auth-port> <username>@127.0.0.1 "sudo -u postgres psql -d auth_db -c 'DROP SCHEMA public CASCADE; CREATE SCHEMA public;'"
```

```
ssh -t -p <enrollment-port> <username>@127.0.0.1 "sudo -u postgres psql -d enrollment_db -c 'DROP SCHEMA public CASCADE; CREATE SCHEMA public;'"
```

```
ssh -t -p <grades-port> <username>@127.0.0.1 "sudo -u postgres psql -d grades_db -c 'DROP SCHEMA public CASCADE; CREATE SCHEMA public;'"
```

```
ssh -t -p <catalog-port> <username>@127.0.0.1 "sudo -u postgres psql -d catalog_db -c 'DROP SCHEMA public CASCADE; CREATE SCHEMA public;'"
```

# **Fault Tolerance Demo & Cluster Shutdown**

## **Simulating Node Failure & Recovery**

* Press Ctrl+C in **Tab 4 (vm-grades)** to stop the Grades service while keeping the other 4 VMs running.  
* Refresh /student/grades in the browser to verify isolated error handling (Grades service unavailable), then navigate to **Enlist** or **Dashboard** to confirm catalog browsing, enlistment, and authentication remain operational.  
* Restart grades-node in **Tab 4** (ENROLLMENT\_HOST=10.0.2.11 CATALOG\_HOST=10.0.2.13 java \-jar \~/grades-node.jar) and reload /student/grades to confirm seamless recovery without restarting view-node.

## **Shutting Down All 5 VMs**

Stop the Spring Boot processes (Ctrl+C in each tab), then power off the VMs cleanly from the host:

```
for vm in vm-view vm-auth vm-enrollment vm-grades vm-catalog; do
  VBoxManage controlvm "$vm" acpipowerbutton
done
```

.