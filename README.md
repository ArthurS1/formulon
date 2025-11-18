# Formulon

![Formulon software logo](/media/logo.svg)

## **About**

**Formulon** aims to be a tiny form builder and storage service with a focus
on privacy.
Every form you build is a tree of questions : a blueprint.
From this blueprint, a form is created and sent to the end user.
Once filled, we match the answers against the original blueprint before storing
it or forwarding it to a message queue.

This software aims to be expandable, hence you can define your own form fields
by creating plugins. Only three builtin fields are provided :

- text field
- multiple choice field
- single choice field

## **Table of Contents**
- [About](#about)
- [Status](#status)
- [Tech stack overview](#tech-stack-overview)
- [Features](#features)
- [Getting Started](#getting-started)
  - [Prerequisites](#prerequisites)
  - [Installation](#installation)
- [Usage](#usage)
- [License](#license)

## **Status**

At moment of writting, this software is in development and not production ready.

## **Tech stack overview**

- Scala 2
- [Http4s](https://http4s.org/)
- [Skunk](https://typelevel.org/skunk/)
- [Cats](https://typelevel.org/cats/) & [Cats effect](https://typelevel.org/cats-effect/)
- [Circe](https://circe.github.io/circe/)

## **Features**

*temporary list of features to be implemented*

- [X] CRUD form schemas for administrators
- [X] maintain an history of the schema versions
- [X] serve the forms
- [X] store form answers related to the schema version
- [ ] authorization
- [ ] plugins and plugin advertisement to clients

## **Getting Started**

### **Prerequisites**

- [SBT](https://www.scala-sbt.org/)
- A running PostgreSQL database.

### **Installation**

```bash
# Clone the repository
git clone https://github.com/yourusername/yourproject.git

# Navigate into the project directory
cd yourproject

# Assemble a fatjar
sbt assembly
```

At this point you should be able to move the jar from `target/scala2.13` to your classpath.

Finally, run all migration scripts from `0-*.sql` (no scripts yet for that).

## **Usage**

```bash
Formulon

An HTTP server that allows the creation and serving of dynamic forms.

USAGE: formulon [OPTIONS]

OPTIONS:
--port PORT         Port to listen from (default 8080)
--ip IP             Ipv4 to listen from (default 0.0.0.0)
--db-user USER      The DBMS user to connect as (default "formulon")
--db-password PASS  The password for this DBMS user (default "test")
--db-host HOST      The host of the DBMS (default "localhost")
--db-port PASS      The port of the DBMS (default "5432")
--db-database DB    The database to connect to (default "formulon")
--help or -h        Shows this message
```

Example:

```bash
java -jar formulon.jar
```

## **License**

This project is licensed under a **Non-Commercial License**.
You are free to:
- Use, copy, and modify the project for **personal, educational, or research purposes**.

You are not allowed to:
- Use this project or its derivatives for **commercial purposes**.

See the [LICENSE](LICENSE) file for full details.

