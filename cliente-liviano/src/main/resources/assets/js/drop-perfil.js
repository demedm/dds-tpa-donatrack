
(function () {

    const menus = [
        {
            toggle: document.getElementById("notificacionesToggle"),
            dropdown: document.getElementById("notificacionesDropdown")
        },
        {
            toggle: document.getElementById("perfilToggle"),
            dropdown: document.getElementById("perfilDropdown")
        }
    ].filter(menu => menu.toggle && menu.dropdown);

    function cerrarMenus() {
        menus.forEach(menu => {
            menu.dropdown.hidden = true;
            menu.toggle.setAttribute("aria-expanded", "false");
        });
    }

    menus.forEach(menu => {

        menu.toggle.addEventListener("click", function (event) {

            event.stopPropagation();

            const estabaAbierto = !menu.dropdown.hidden;

            cerrarMenus();

            if (!estabaAbierto) {
                menu.dropdown.hidden = false;
                menu.toggle.setAttribute("aria-expanded", "true");
            }

        });

        menu.dropdown.addEventListener("click", function (event) {
            event.stopPropagation();
        });

    });

    document.addEventListener("click", cerrarMenus);

    document.addEventListener("keydown", function (event) {
        if (event.key === "Escape") {
            cerrarMenus();
        }
    });

})();
