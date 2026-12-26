package com.yourockbg.core.cdn;

import com.adobe.granite.ui.components.ds.DataSource;
import com.adobe.granite.ui.components.ds.SimpleDataSource;
import com.day.cq.commons.jcr.JcrConstants;
import io.wcm.testing.mock.aem.junit5.AemContext;
import io.wcm.testing.mock.aem.junit5.AemContextExtension;
import org.apache.sling.api.resource.Resource;
import org.apache.sling.api.resource.ValueMap;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayNameGeneration;
import org.junit.jupiter.api.DisplayNameGenerator;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith({AemContextExtension.class, MockitoExtension.class})
@DisplayNameGeneration(DisplayNameGenerator.ReplaceUnderscores.class)
class CdnPurgeKeysDatasourceServletTest {

    private final AemContext context = new AemContext();

    @Mock
    private CdnPurgeKeyServiceFactory cdnPurgeKeyServiceFactory;

    private CdnPurgeKeysDatasourceServlet servlet;

    @BeforeEach
    void setUp() {
        context.registerService(CdnPurgeKeyServiceFactory.class, cdnPurgeKeyServiceFactory);
        servlet = context.registerInjectActivateService(CdnPurgeKeysDatasourceServlet.class);
    }

    @Test
    void doGet_sets_empty_data_source_when_purge_keys_map_is_null() throws IOException {
        when(cdnPurgeKeyServiceFactory.getAvailablePurgeKeys()).thenReturn(null);

        servlet.doGet(context.request(), context.response());

        DataSource dataSource = assertInstanceOf(
                SimpleDataSource.class,
                context.request().getAttribute(DataSource.class.getName())
        );
        assertFalse(dataSource.iterator().hasNext());
        verify(cdnPurgeKeyServiceFactory).getAvailablePurgeKeys();
    }

    @Test
    void doGet_sets_empty_data_source_when_purge_keys_map_is_empty() throws IOException {
        when(cdnPurgeKeyServiceFactory.getAvailablePurgeKeys()).thenReturn(Collections.emptyMap());

        servlet.doGet(context.request(), context.response());

        DataSource dataSource = assertInstanceOf(
                SimpleDataSource.class,
                context.request().getAttribute(DataSource.class.getName())
        );
        assertFalse(dataSource.iterator().hasNext());
        verify(cdnPurgeKeyServiceFactory).getAvailablePurgeKeys();
    }

    @Test
    void doGet_populates_data_source_with_option_resources_for_available_purge_keys() throws IOException {
        Map<String, String> purgeKeys = new LinkedHashMap<>();
        purgeKeys.put("dev", "dev-purge-key");
        purgeKeys.put("stage", "stage-purge-key");
        purgeKeys.put("prod", "prod-purge-key");
        when(cdnPurgeKeyServiceFactory.getAvailablePurgeKeys()).thenReturn(purgeKeys);

        servlet.doGet(context.request(), context.response());

        DataSource dataSource = assertInstanceOf(
                SimpleDataSource.class,
                context.request().getAttribute(DataSource.class.getName())
        );
        List<Resource> resources = new ArrayList<>();
        dataSource.iterator().forEachRemaining(resources::add);

        assertEquals(3, resources.size());

        List<Map.Entry<String, String>> expectedEntries = new ArrayList<>(purgeKeys.entrySet());
        for (int i = 0; i < expectedEntries.size(); i++) {
            Resource resource = resources.get(i);
            Map.Entry<String, String> expected = expectedEntries.get(i);

            assertSame(context.resourceResolver(), resource.getResourceResolver());
            assertEquals(JcrConstants.NT_UNSTRUCTURED, resource.getResourceType());

            ValueMap valueMap = resource.getValueMap();
            assertNotNull(valueMap);
            assertEquals(expected.getKey(), valueMap.get("text", String.class));
            assertEquals(expected.getValue(), valueMap.get("value", String.class));
        }

        verify(cdnPurgeKeyServiceFactory).getAvailablePurgeKeys();
    }
}
