(function (window, $) {
    "use strict";

    function open(href, newWindow) {
        if (newWindow) {
            window.open(href);
        } else {
            window.location = href;
        }
    }

    $(window).adaptTo("foundation-registry").register("foundation.form.response.ui.success", {
        name: "yourock.prompt.open",
        handler: function (form, config) {
            const ui = $(window).adaptTo("foundation-ui");
            ui.prompt(config.title, config.message, "success", [{
                text: Granite.I18n.get("Done"),
                handler: function () {
                }
            }, {
                text: Granite.I18n.get("Open"),
                primary: true,
                handler: function () {
                    const host = $(form).find("[name='host']").val();
                    if (host && host.trim()) {
                        open(host.trim(), true);
                    }
                }
            }]);
        }
    });
})(window, Granite.$);
