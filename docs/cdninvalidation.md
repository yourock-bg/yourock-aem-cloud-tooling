# CDN Invalidation

Flush the Adobe Experience Manager as a Cloud Service (AEMaaCS) CDN cache directly from the AEM Author UI using environment-specific purge keys, purge modes, surrogate keys, and optional custom request headers.

## OSGi Configuration

Before using the tool, configure at least one `CdnPurgeKeyService` factory OSGi configuration so the **Environment Purge Key** dropdown has available entries.

### Example Configuration

Create a factory configuration file such as `com.yourockbg.core.cdn.CdnPurgeKeyService~stage.cfg.json`:

```json
{
  "environment": "stage",
  "purgeKey": "$[secret:STAGE_PURGE_KEY]"
}
```

* **`environment`**: Target environment identifier. Supported options are `rde`, `dev`, `stage`, and `prod`.
* **`purgeKey`**: The CDN purge key for that environment. Always store this value as a Cloud Manager secret environment variable (`$[secret:...]`) rather than committing plaintext keys.

### Run Modes and Multiple Configurations

* **Recommended setup:** Place one configuration per environment in its matching Author run-mode folder (`config.author.dev`, `config.author.stage`, `config.author.prod`) so each AEM environment only exposes its own purge key.
* **Multiple configs in one AEM environment:** Because `CdnPurgeKeyService` is a factory configuration, you can also deploy multiple configs (for example `~dev.cfg.json` and `~stage.cfg.json`) to a single AEM environment—for instance, to allow flushing the `stage` CDN cache from `dev` author.

## How to Use

1. In AEM, navigate to **Tools** -> **YouRock - Tools** and open **CDN Cache Flush** (or go directly to `/cdn-flush`).

2. Configure the purge request fields:

   * **Host** *(required)*: Enter the target host URL or IP. You can also include a concrete path to flush a specific resource (for example, `https://your-domain.com` or `https://your-domain.com/test`).
   * **Environment Purge Key** *(required)*: Select the configured environment whose purge key will be sent in the `X-AEM-Purge-Key` header.
   * **Purge Type**: Choose how the CDN should handle the cached content:
     * **Hard** *(default)* — Removes the cached resource immediately. Avoid excessive use as it increases traffic to the origin server.
     * **Soft** — Marks the cached resource as stale and fetches the latest version from the origin server.
     * **All** — Removes all cached resources from the CDN cache.
   * **Surrogate Key(s)** *(optional)*: Enter comma-separated surrogate keys for the resource groups to purge (for example, `company-assets,company-en-us`).
   * **Extra Request Headers** *(optional)*: Add custom HTTP headers to include on the `PURGE` request using the `<header_name>:<header_value>` format (for example, `Authorization: Bearer <token>`).

3. Click **Submit** to send the `PURGE` request.

4. When the request succeeds, a **Cache Flushed** confirmation prompt is displayed:

   ![CDN Cache Flush success prompt](assets/cdninvalidation-success.png)

   * Click **Done** to close the prompt.
   * Click **Open** to open the URL from the **Host** field in a new browser tab.
