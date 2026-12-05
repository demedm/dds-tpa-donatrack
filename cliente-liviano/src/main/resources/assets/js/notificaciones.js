
(function () {

    const toggle = document.getElementById("notificacionesToggle");
    const dropdown = document.getElementById("notificacionesDropdown");

    if (!toggle || !dropdown) return;

    // Abrir y cerrar
    toggle.addEventListener("click", function (event) {

        event.stopPropagation();

        const abierto = !dropdown.hidden;

        dropdown.hidden = abierto;

        toggle.setAttribute("aria-expanded", String(!abierto));

    });

    // Evitar que un clic dentro cierre el panel
    dropdown.addEventListener("click", function (event) {
        event.stopPropagation();
    });

    // Cerrar al hacer clic afuera
    document.addEventListener("click", function () {

        dropdown.hidden = true;

        toggle.setAttribute("aria-expanded", "false");

    });

    // Cerrar con Escape
    document.addEventListener("keydown", function (event) {

        if (event.key === "Escape") {

            dropdown.hidden = true;

            toggle.setAttribute("aria-expanded", "false");

        }

    });

})();