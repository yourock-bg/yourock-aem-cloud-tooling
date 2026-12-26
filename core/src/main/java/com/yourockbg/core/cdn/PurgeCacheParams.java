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

/**
 * Immutable parameter object encapsulating CDN cache purge request parameters
 * parsed from a {@link SlingHttpServletRequest}.
 *
 * @author martinknyazyan
 */
public class PurgeCacheParams {
    private final String purgeKey;
    private final PurgeType purgeType;
    private final String host;
    private final String surrogateKey;
    private final Map<String, String> extraHeaders;

    /**
     * Creates a new {@link PurgeCacheParams} instance.
     *
     * @param purgeKey     the CDN purge key sent in {@code X-AEM-Purge-Key}
     * @param purgeType    the purge mode sent in {@code X-AEM-Purge}
     * @param host         the target host URI to purge
     * @param surrogateKey space-separated surrogate keys for {@code Surrogate-Key}
     * @param extraHeaders additional HTTP headers to include on the purge request
     */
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

    /**
     * Returns the CDN purge key.
     *
     * @return the purge key
     */
    public String getPurgeKey() {
        return purgeKey;
    }

    /**
     * Returns the {@link PurgeType} mode.
     *
     * @return the purge type
     */
    public PurgeType getPurgeType() {
        return purgeType;
    }

    /**
     * Returns the target host URI string.
     *
     * @return the host URI
     */
    public String getHost() {
        return host;
    }

    /**
     * Returns the space-separated surrogate keys, or an empty string if none were provided.
     *
     * @return the surrogate key header value
     */
    public String getSurrogateKey() {
        return surrogateKey;
    }

    /**
     * Returns an unmodifiable map of additional HTTP headers to send with the purge request.
     *
     * @return map of extra header names to values
     */
    public Map<String, String> getExtraHeaders() {
        return extraHeaders;
    }

    /**
     * Returns a string representation with the {@code purgeKey} masked as {@code <secret>}.
     *
     * @return masked string representation of these parameters
     */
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

    /**
     * Parses {@link PurgeCacheParams} from the {@code purgeKey}, {@code purgeType},
     * {@code host}, {@code surrogateKey}, and {@code extraHeaders} parameters of
     * the given {@link SlingHttpServletRequest}.
     *
     * <p>Whitespace is stripped from {@code surrogateKey} and commas are replaced with
     * spaces. Each {@code extraHeaders} value is split on the first {@code :} into a
     * trimmed header name and value.</p>
     *
     * @param request the incoming Sling request
     * @return a populated {@link PurgeCacheParams} instance
     */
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

    /**
     * Checks whether both {@code purgeKey} and {@code host} are non-blank.
     *
     * @return {@code true} if required parameters are present and non-blank
     */
    public boolean isValid() {
        return StringUtils.isNoneBlank(purgeKey, host);
    }

    /**
     * Supported CDN cache purge modes sent via the {@code X-AEM-Purge} header.
     */
    public enum PurgeType {
        /**
         * Hard purge mode ({@code "hard"}).
         */
        HARD("hard"),
        /**
         * Soft purge mode ({@code "soft"}).
         */
        SOFT("soft"),
        /**
         * Purge all mode ({@code "all"}).
         */
        ALL("all");

        private final String value;

        PurgeType(String value) {
            this.value = value;
        }

        /**
         * Returns the HTTP header value corresponding to this purge type.
         *
         * @return the purge type header value
         */
        public String getValue() {
            return value;
        }

        /**
         * Resolves a {@link PurgeType} from its string value, defaulting to
         * {@link #SOFT} when {@code value} is {@code null} or unrecognized.
         *
         * @param value the string value to resolve
         * @return the matching {@link PurgeType}, or {@link #SOFT}
         */
        public static PurgeType from(final String value) {
            return Arrays.stream(values())
                    .filter(v -> v.value.equals(value))
                    .findFirst()
                    .orElse(SOFT);
        }
    }
}
