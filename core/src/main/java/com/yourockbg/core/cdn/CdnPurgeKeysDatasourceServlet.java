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
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.servlet.Servlet;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;


@SlingServletResourceTypes(
        resourceTypes = CdnPurgeKeysDatasourceServlet.RESOURCE_TYPE,
        methods = HttpConstants.METHOD_GET
)
@Component(
        service = Servlet.class,
        immediate = true
)
public class CdnPurgeKeysDatasourceServlet extends SlingSafeMethodsServlet {
    private static final Logger log = LoggerFactory.getLogger(CdnPurgeKeysDatasourceServlet.class);
    private static final String PN_TEXT = "text";
    private static final String PN_VALUE = "value";

    static final String RESOURCE_TYPE = "cdn/purge/keys";

    private final CdnPurgeKeyServiceFactory cdnPurgeKeyServiceFactory;

    @Activate
    public CdnPurgeKeysDatasourceServlet(@Reference final CdnPurgeKeyServiceFactory factory) {
        cdnPurgeKeyServiceFactory = factory;
    }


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
            final ValueMap vm = new ValueMapDecorator(new HashMap<>());
            final String key = entry.getKey();
            final String value = entry.getValue();
            vm.put(PN_TEXT, key);
            vm.put(PN_VALUE, value);
            optionList.add(new ValueMapResource(request.getResourceResolver(), new ResourceMetadata(), JcrConstants.NT_UNSTRUCTURED, vm));
        }
        request.setAttribute(DataSource.class.getName(), new SimpleDataSource(optionList.iterator()));
    }
}
