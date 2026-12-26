package com.yourockbg.core.cdn;

import org.apache.commons.lang3.ArrayUtils;
import org.apache.commons.lang3.ObjectUtils;
import org.apache.commons.lang3.StringUtils;
import org.apache.commons.lang3.Strings;
import org.apache.sling.api.SlingHttpServletRequest;

import java.util.Arrays;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;
import java.util.stream.Stream;

public class PurgeCacheParams {
    private final String purgeKey;
    private final PurgeType purgeType;
    private final String host;
    private final String surrogateKey;
    private final Map<String, String> extraHeaders;

    public PurgeCacheParams(final String purgeKey,
                            final PurgeType purgeType,
                            final String host,
                            final String surrogateKey,
                            final Map<String, String> extraHeaders) {
        this.purgeKey = purgeKey;
        this.purgeType = purgeType;
        this.host = host;
        this.surrogateKey = surrogateKey;
        this.extraHeaders = extraHeaders;
    }

    public String getPurgeKey() {
        return purgeKey;
    }

    public PurgeType getPurgeType() {
        return purgeType;
    }

    public String getHost() {
        return host;
    }

    public String getSurrogateKey() {
        return surrogateKey;
    }

    public Map<String, String> getExtraHeaders() {
        return extraHeaders;
    }

    @Override
    public String toString() {
        return "PurgeCacheParams{" +
                "purgeKey='" + "<secret>" + '\'' +
                ", purgeType=" + purgeType +
                ", host='" + host + '\'' +
                ", surrogateKey='" + surrogateKey + '\'' +
                ", extraHeaders=" + extraHeaders.keySet() +
                '}';
    }

    public static PurgeCacheParams from(final SlingHttpServletRequest request) {
        final String purgeKey = request.getParameter("purgeKey");
        final String purgeType = request.getParameter("purgeType");
        final String host = request.getParameter("host");
        final String surrogateKey = Optional.ofNullable(request.getParameter("surrogateKey"))
                .map(StringUtils::deleteWhitespace)
                .map(sk -> Strings.CS.replace(sk, ",", StringUtils.SPACE))
                .orElse(StringUtils.EMPTY);
        final String[] headers = ObjectUtils.getIfNull(request.getParameterValues("extraHeaders"), ArrayUtils.EMPTY_STRING_ARRAY);
        final Map<String, String> httpHeaders = Stream.of(headers)
                .map(header -> header.split(":", 2))
                .filter(parts -> parts.length == 2)
                .collect(Collectors.toUnmodifiableMap(
                        parts -> parts[0].trim(),
                        parts -> parts[1].trim(),
                        (v1, v2) -> v1
                ));
        return new PurgeCacheParams(purgeKey, PurgeType.from(purgeType), host, surrogateKey, httpHeaders);
    }

    public boolean isValid() {
        return StringUtils.isNoneBlank(purgeKey, host);
    }

    public enum PurgeType {
        HARD("hard"),
        SOFT("soft"),
        ALL("all");

        private final String value;

        PurgeType(String value) {
            this.value = value;
        }

        public String getValue() {
            return value;
        }

        public static PurgeType from(final String value) {
            return Arrays.stream(values())
                    .filter(v -> v.value.equals(value))
                    .findFirst()
                    .orElse(SOFT);
        }
    }
}
