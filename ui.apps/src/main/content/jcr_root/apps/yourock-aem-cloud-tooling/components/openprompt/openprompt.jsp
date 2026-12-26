<%
%>
<%@ include file="/libs/granite/ui/global.jsp" %>
<%
%>
<%@ page session="false"
%>
<%@ page import="com.adobe.granite.ui.components.AttrBuilder" %>
<%@ page import="com.adobe.granite.ui.components.Config" %>
<%@ page import="com.adobe.granite.ui.components.Tag" %>
<%@ page import="org.apache.sling.commons.json.io.JSONStringer" %>
<%
    Config cfg = cmp.getConfig();
    Tag tag = cmp.consumeTag();
    AttrBuilder attrs = tag.getAttrs();
    cmp.populateCommonAttrs(attrs);

    JSONStringer json = new JSONStringer();
    json.object();

    json.key("name").value("yourock.prompt.open");
    json.key("title").value(i18n.getVar(cfg.get("jcr:title", String.class)));
    json.key("message").value(i18n.getVar(cfg.get("text", String.class)));

    json.endObject();

    attrs.addClass("foundation-form-response-ui-success");
    attrs.add("data-foundation-form-response-ui-success", json.toString());

%>
<meta <%= attrs %>>