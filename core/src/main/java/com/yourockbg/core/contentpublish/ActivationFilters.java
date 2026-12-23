package com.yourockbg.core.contentpublish;

import org.apache.sling.api.SlingHttpServletRequest;

/**
 * Immutable filter criteria controlling which repository resources are eligible
 * for replication during a tree activation or invalidation run.
 *
 * @author martinknyazyan
 */
public final class ActivationFilters {

    /**
     * When {@code true}, only resources whose
     * {@link com.day.cq.replication.ReplicationStatus#isActivated()}
     * is {@code true} are processed.
     */
    private final boolean onlyActivated;

    /**
     * When {@code true}, resources whose
     * {@link com.day.cq.replication.ReplicationStatus#isDeactivated()}
     * is {@code true} are skipped.
     */
    private final boolean ignoreDeactivated;

    /**
     * When {@code true}, only resources whose last modified timestamp is
     * strictly later than their last published timestamp are processed.
     */
    private final boolean onlyModified;

    /**
     * Creates a new {@link ActivationFilters} instance.
     *
     * @param onlyActivated     when {@code true}, only activated resources are processed
     * @param ignoreDeactivated when {@code true}, deactivated resources are skipped
     * @param onlyModified      when {@code true}, only modified resources are processed
     */
    public ActivationFilters(final boolean onlyActivated,
                             final boolean ignoreDeactivated,
                             final boolean onlyModified) {
        this.onlyActivated = onlyActivated;
        this.ignoreDeactivated = ignoreDeactivated;
        this.onlyModified = onlyModified;
    }

    /**
     * Builds an {@link ActivationFilters} instance from the {@code onlyActivated},
     * {@code ignoreDeactivated}, and {@code onlyModified} parameters of the given
     * Sling request. Missing or non-{@code "true"} values evaluate to {@code false}.
     *
     * @param request the incoming HTTP request carrying the filter parameters
     * @return a populated {@link ActivationFilters} instance
     */
    public static ActivationFilters from(final SlingHttpServletRequest request) {
        return new ActivationFilters(
                Boolean.parseBoolean(request.getParameter("onlyActivated")),
                Boolean.parseBoolean(request.getParameter("ignoreDeactivated")),
                Boolean.parseBoolean(request.getParameter("onlyModified")));
    }

    public boolean isOnlyActivated() {
        return onlyActivated;
    }

    public boolean isIgnoreDeactivated() {
        return ignoreDeactivated;
    }

    public boolean isOnlyModified() {
        return onlyModified;
    }
}
