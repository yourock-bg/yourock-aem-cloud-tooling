# YouRock AEMaaCS Tooling

This project provides helpful administrative tools for Adobe Experience Manager as a Cloud Service (AEMaaCS).

## Prerequisites

* **JDK:** 11+
* **AEMaaCS:** `2026.1.x+`

## Accessing the Tools

All tools provided by this project can be found in AEM by navigating to **Tools** -> **YouRock - Tools**:

![YouRock - Tools navigation](docs/assets/tools.png)

## Available Tools

* [Tree Activation](docs/treeactivation.md) — A cloud-ready version of the AEM on-prem Tree Activation tool for publishing `cq:Page` subtrees or invalidating Dispatcher cache.

## Installation

1. Add the Maven dependency to your parent `pom.xml` (check [Releases](https://github.com/yourock-bg/yourock-aem-cloud-tooling/releases) for the latest version):

   ```xml
   <dependency>
       <groupId>com.yourock-bg</groupId>
       <artifactId>yourock-aem-cloud-tooling.all</artifactId>
       <version>1.0.0</version>
       <type>zip</type>
   </dependency>
   ```

2. In your `all` module's `pom.xml`, add the following `<embedded>` configuration to `filevault-package-maven-plugin`:

   ```xml
   <embedded>
       <groupId>com.yourock-bg</groupId>
       <artifactId>yourock-aem-cloud-tooling.all</artifactId>
       <target>/apps/yourcompany-vendor-packages/container/install</target>
   </embedded>
   ```

## How to Build

To build all modules, run in the project root directory with Maven 3:

```bash
mvn clean install
```

To build and deploy the `all` package to a local AEM author instance:

```bash
mvn clean install -PautoInstallSinglePackage
```

To deploy only the core OSGi bundle to author:

```bash
mvn clean install -PautoInstallBundle
```

## Testing

To run unit tests:

```bash
mvn clean test
```
