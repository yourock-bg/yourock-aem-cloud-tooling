package com.yourockbg.core;

import org.apache.sling.api.resource.LoginException;
import org.apache.sling.api.resource.ResourceResolver;
import org.apache.sling.api.resource.ResourceResolverFactory;
import org.junit.jupiter.api.DisplayNameGeneration;
import org.junit.jupiter.api.DisplayNameGenerator;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayNameGeneration(DisplayNameGenerator.ReplaceUnderscores.class)
class ResourceResolverProviderTest {

    private static final String SUBSERVICE = "test-service";

    @Mock
    private ResourceResolverFactory resourceResolverFactory;

    @Mock
    private ResourceResolver resourceResolver;

    @InjectMocks
    private ResourceResolverProvider provider;

    @Test
    void getResourceResolver_returns_resolver_for_valid_subservice() throws LoginException {
        Map<String, Object> expectedAuthInfo = Map.of(ResourceResolverFactory.SUBSERVICE, SUBSERVICE);
        when(resourceResolverFactory.getServiceResourceResolver(expectedAuthInfo)).thenReturn(resourceResolver);

        ResourceResolver result = provider.getResourceResolver(SUBSERVICE);

        assertSame(resourceResolver, result);
        verify(resourceResolverFactory).getServiceResourceResolver(expectedAuthInfo);
    }

    @Test
    void getResourceResolver_throws_IllegalStateException_when_LoginException_occurs() throws LoginException {
        LoginException loginException = new LoginException("Access denied");
        when(resourceResolverFactory.getServiceResourceResolver(anyMap())).thenThrow(loginException);

        IllegalStateException exception = assertThrows(
                IllegalStateException.class,
                () -> provider.getResourceResolver(SUBSERVICE)
        );

        assertEquals("Could not get resource resolver for " + SUBSERVICE, exception.getMessage());
        assertSame(loginException, exception.getCause());
    }

    @Test
    void getResourceResolver_throws_NullPointerException_when_service_is_null() {
        assertThrows(NullPointerException.class, () -> provider.getResourceResolver(null));
        verifyNoInteractions(resourceResolverFactory);
    }
}