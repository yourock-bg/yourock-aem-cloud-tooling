package com.yourockbg.core.cdn;

import com.adobe.granite.ui.components.ds.DataSource;
import com.adobe.granite.ui.components.ds.SimpleDataSource;
import com.adobe.granite.ui.components.ds.ValueMapResource;
import com.day.cq.commons.jcr.JcrConstants;
import org.apache.commons.collections4.IteratorUtils;
import org.apache.commons.collections4.MapUtils;
import org.apache.sling.api.SlingHttpServletRequest;
import org.apache.sling.api.SlingHttpServletResponse;
import org.apache.sling.api.resource.Resource;
import org.apache.sling.api.resource.ResourceMetadata;
import org.apache.sling.api.resource.ValueMap;
import org.apache.sling.api.servlets.HttpConstants;
import org.apache.sling.api.servlets.SlingSafeMethodsServlet;
import org.apache.sling.api.wrappers.ValueMapDecorator;
import org.apache.sling.servlets.annotations.SlingServletResourceTypes;
import org.osgi.service.component.annotations.Activate;
import org.osgi.service.component.annotations.Component;
import org.osgi.service.component.annotations.Reference;

import javax.servlet.Servlet;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;


/**
 * Granite UI {@link DataSource} servlet that populates dropdown options for
 * configured CDN purge keys from {@link CdnPurgeKeyServiceFactory}.
 *
 * @author martinknyazyan
 */
@SlingServletResourceTypes(
        resourceTypes = CdnPurgeKeysDatasourceServlet.RESOURCE_TYPE,
        methods = HttpConstants.METHOD_GET
)
@Component(
        service = Servlet.class,
        immediate = true
)
public class CdnPurgeKeysDatasourceServlet extends SlingSafeMethodsServlet {
    private static final String PN_TEXT = "text";
    private static final String PN_VALUE = "value";

    /**
     * Sling resource type handled by this datasource servlet.
     */
    static final String RESOURCE_TYPE = "cdn/purge/keys";

    private final CdnPurgeKeyServiceFactory cdnPurgeKeyServiceFactory;

    /**
     * Creates a new {@link CdnPurgeKeysDatasourceServlet} bound to the given
     * {@link CdnPurgeKeyServiceFactory}.
     *
     * @param factory the factory tracking configured {@link CdnPurgeKeyService} instances
     */
    @Activate
    public CdnPurgeKeysDatasourceServlet(@Reference final CdnPurgeKeyServiceFactory factory) {
        cdnPurgeKeyServiceFactory = factory;
    }


    /**
     * Populates the {@link DataSource} request attribute with a {@link SimpleDataSource}
     * containing option resources for each available purge key, or an empty
     * {@link SimpleDataSource} when none are configured.
     *
     * @param request  the incoming Sling GET request
     * @param response the Sling HTTP response
     * @throws IOException if an I/O error occurs while handling the request
     */
    @Override
    protected void doGet(SlingHttpServletRequest request, SlingHttpServletResponse response)
            throws IOException {
        final Map<String, String> availablePurgeKeys = cdnPurgeKeyServiceFactory.getAvailablePurgeKeys();
        if (MapUtils.isEmpty(availablePurgeKeys)) {
            request.setAttribute(DataSource.class.getName(), new SimpleDataSource(IteratorUtils.emptyIterator()));
            return;
        }
        final List<Resource> optionList = new ArrayList<>();
        for (final Map.Entry<String, String> entry : availablePurgeKeys.entrySet()) {
            final String key = entry.getKey();
            final String value = entry.getValue();
            final ValueMap vm = new ValueMapDecorator(Map.of(PN_TEXT, key, PN_VALUE, value));
            optionList.add(new ValueMapResource(request.getResourceResolver(), new ResourceMetadata(), JcrConstants.NT_UNSTRUCTURED, vm));
        }
        request.setAttribute(DataSource.class.getName(), new SimpleDataSource(optionList.iterator()));
    }
}
