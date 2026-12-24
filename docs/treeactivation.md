# Tree Activation

A cloud-ready version of the AEM on-prem Tree Activation tool for Adobe Experience Manager as a Cloud Service (AEMaaCS).

## Limitations

* Currently, this tool can only be used to publish `cq:Page` resources.

## How to Use

1. In AEM, navigate to **Tools** -> **YouRock - Tools** and click on the **Content Publish** tool:

   ![Content Publish tool card](assets/treeactivation-tool.png)

2. In the **Tree Activation** screen, configure the following fields:

   ![Tree Activation tool](assets/treeactivation.png)

   * **Content Path:** Enter or browse to the root page path (for example, `/content/your-site`).
   * **Replication Type:** Choose one of the following options:
     * **Activate** — publishes the matching pages to the publish instance. You can optionally narrow the scope using **Only Activated**, **Only Modified**, and **Ignore Deactivated**.
     * **Invalidate** — flushes the Dispatcher cache for activated pages under the selected path.
   * **Dry Run ?:** When checked, simulates the selected operation and streams the matching pages in the live output without actually activating or invalidating them.
3. Click **Run** to execute the operation and view live replication events in the output panel below.
