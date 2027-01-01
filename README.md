# YouRock AEMaaCS Tooling

[![Maven Central](https://img.shields.io/maven-central/v/com.yourock-bg/yourock-aem-cloud-tooling.all)](https://central.sonatype.com/artifact/com.yourock-bg/yourock-aem-cloud-tooling.all)
[![GitHub Release](https://img.shields.io/github/v/release/yourock-bg/yourock-aem-cloud-tooling)](https://github.com/yourock-bg/yourock-aem-cloud-tooling/releases)

This project provides helpful administrative tools for Adobe Experience Manager as a Cloud Service (AEMaaCS).

## Prerequisites

* **JDK:** 11+
* **AEMaaCS:** `2026.1.x+`

## Accessing the Tools

All tools provided by this project can be found in AEM by navigating to **Tools** -> **YouRock - Tools**:

![YouRock - Tools navigation](docs/assets/tools.png)

## Available Tools

* [Tree Activation](docs/treeactivation.md) — A cloud-ready version of the AEM on-prem Tree Activation tool for publishing `cq:Page` subtrees or invalidating Dispatcher cache.
* [CDN Invalidation](docs/cdninvalidation.md) — Flush AEMaaCS CDN cache using environment-specific purge keys, purge types (`Hard`, `Soft`, `All`), surrogate keys, and custom headers.

## Installation

### Option 1: Embed via Maven Central (Recommended for AEMaaCS)

1. Add the dependency to your parent `pom.xml` (check [Releases](https://github.com/yourock-bg/yourock-aem-cloud-tooling/releases) for the latest version):

   ```xml
   <dependency>
       <groupId>com.yourock-bg</groupId>
       <artifactId>yourock-aem-cloud-tooling.all</artifactId>
       <version><!-- Replace with the latest release version --></version>
       <type>zip</type>
   </dependency>
   ```

2. In your `all` module's `pom.xml`, add the dependency to `<dependencies>` and configure `<embedded>` inside `filevault-package-maven-plugin`:

   ```xml
   <embedded>
       <groupId>com.yourock-bg</groupId>
       <artifactId>yourock-aem-cloud-tooling.all</artifactId>
       <type>zip</type>
       <target>/apps/yourcompany-vendor-packages/container/install</target>
   </embedded>
   ```

### Option 2: Manual Installation (Local SDK)

Download `yourock-aem-cloud-tooling.all-1.0.0.zip` directly from the [GitHub Releases](https://github.com/yourock-bg/yourock-aem-cloud-tooling/releases) page and upload/install it via **CRX Package Manager** (`/crx/packmgr`).

## Logging

To enable logging for the core bundle (`com.yourockbg.core`), add an OSGi logger configuration such as `org.apache.sling.commons.log.LogManager.factory.config~yourock-aemaacs-tools.cfg.json` to your project's `ui.config` module (e.g. under `/apps/<your-project>/osgiconfig/config`). For more insights when troubleshooting, use the `DEBUG` log level:

```json
{
  "org.apache.sling.commons.log.names": [
    "com.yourockbg.core"
  ],
  "org.apache.sling.commons.log.level": "$[env:LOG_LEVEL;default=DEBUG]",
  "org.apache.sling.commons.log.file": "logs/error.log"
}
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

## Contributing

Contributions are welcome! Please read the [Contributing Guidelines](CONTRIBUTING.md) before submitting a Pull Request.

By participating in this project, you agree to abide by our [Code of Conduct](CODE_OF_CONDUCT.md).
