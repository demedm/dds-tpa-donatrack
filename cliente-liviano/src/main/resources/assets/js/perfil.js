

(function () {

    const pagina = document.querySelector(".perfil-pagina");
    if (!pagina) return;

    // =========================================
    // NAVEGACIÓN
    // =========================================

    const botonesNav = document.querySelectorAll(".perfil-nav-item");

    const secciones = {
        informacion: document.getElementById("seccion-informacion"),
        seguridad: document.getElementById("seccion-seguridad")
    };

    botonesNav.forEach(boton => {

        boton.addEventListener("click", function () {

            const destino = this.dataset.seccion;

            botonesNav.forEach(b => b.classList.remove("activo"));
            this.classList.add("activo");

            Object.values(secciones).forEach(seccion => {
                seccion.classList.remove("activa");
            });

            secciones[destino].classList.add("activa");

        });

    });


    // =========================================
    // ELEMENTOS DEL PERFIL
    // =========================================

    const formPerfil = document.getElementById("formPerfil");
    const camposPerfil = document.getElementById("camposPerfil");

    const editarBtn = document.getElementById("editarPerfil");
    const cancelarBtn = document.getElementById("cancelarEdicion");

    const accionesPerfil = document.getElementById("accionesPerfil");
    const mensajePerfil = document.getElementById("mensajePerfil");

    const perfilNombre = document.getElementById("perfilNombre");
    const perfilTipo = document.getElementById("perfilTipoUsuario");
    const perfilAvatar = document.getElementById("perfilAvatar");

    let datosOriginales = null;
    let camposActuales = [];

    const agregarMailBtn = document.getElementById("agregarMail");


    // =========================================
    // DETERMINAR TIPO DE USUARIO
    // =========================================

    function obtenerTipoUsuario(datos) {

        const rol = pagina.dataset.rol?.toUpperCase();
        const tipoPersona = pagina.dataset.tipoPersona?.toUpperCase();

        switch (rol) {

            case "DONANTE":

                if (tipoPersona === "FISICA") {
                    return "fisica";
                }

                if (tipoPersona === "JURIDICA") {
                    return "juridica";
                }

                // Respaldo según los atributos recibidos.
                if (datos.apellido || datos.edad || datos.genero) {
                    return "fisica";
                }

                if (datos.rubro || datos.tipoJuridica) {
                    return "juridica";
                }

                throw new Error("No se pudo determinar el tipo de donante.");

            case "BENEFICIARIO":
                return "beneficiario";

            case "ADMIN":
                return "admin";

            default:
                throw new Error("El rol del usuario no es válido.");
        }
    }


    // =========================================
    // DEFINICIÓN DE CAMPOS
    // =========================================

    function obtenerCampos(tipo) {

        const comunes = [
            {
                key: "nombre",
                label: "Nombre identificador",
                editable: true
            },
            {
                key: "mail",
                label: "Correo electrónico",
                editable: true,
                tipo: "email",
                multiple: true
            },
            {
                key: "telefono",
                label: "Teléfono",
                editable: true
            }
        ];

        if (tipo === "fisica") {

            return [
                {
                    key: "nombre",
                    label: "Nombre",
                    editable: true
                },
                {
                    key: "apellido",
                    label: "Apellido",
                    editable: true
                },
                {
                    key: "edad",
                    label: "Edad",
                    editable: true,
                    tipo: "number"
                },
                {
                    key: "genero",
                    label: "Género",
                    editable: true
                },
                {
                    key: "mail",
                    label: "Correo electrónico",
                    editable: true,
                    tipo: "email",
                    multiple: true
                },
                {
                    key: "telefono",
                    label: "Teléfono",
                    editable: true
                },
                {
                    key: "direccion",
                    label: "Dirección",
                    editable: true
                }
            ];

        }

        if (tipo === "juridica") {

            return [
                comunes[0],
                {
                    key: "rubro",
                    label: "Rubro",
                    editable: true
                },
                {
                    key: "tipoJuridica",
                    label: "Tipo de entidad jurídica",
                    editable: true
                },
                comunes[1],
                comunes[2]
            ];

        }

        if (tipo === "beneficiario") {

            return [
                {
                    key: "nombre",
                    label: "Razón social",
                    editable: true
                },
                {
                    key: "tipoEntidad",
                    label: "Tipo de entidad",
                    editable: true
                },
                {
                    key: "direccion",
                    label: "Dirección",
                    editable: true
                },
                comunes[1],
                comunes[2]
            ];

        }

        return [
            {
                key: "nombre",
                label: "Nombre",
                editable: false
            },
            {
                key: "mail",
                label: "Correo electrónico",
                editable: false,
                multiple: true
            }
        ];

    }


    // =========================================
    // NORMALIZAR DATOS
    // =========================================

    function normalizarDatos(datos) {

        return {
            ...datos,

            nombre: datos.nombre || "",
            apellido: datos.apellido || "",
            mail: Array.isArray(datos.mail)
                ? datos.mail.join(", ")
                : (datos.mail || ""),

            telefono: datos.telefono || "",
            edad: datos.edad ?? "",
            genero: datos.genero || "",
            direccion: datos.direccion || "",
            rubro: datos.rubro || "",
            tipoEntidad: datos.tipoEntidad || "",
            tipoJuridica: datos.tipoJuridica || ""
        };

    }


    // =========================================
    // MOSTRAR PERFIL
    // =========================================

    function mostrarPerfil(datos) {

        const tipo = obtenerTipoUsuario(datos);

        camposActuales = obtenerCampos(tipo);

        datosOriginales = normalizarDatos(datos);

        perfilTipo.textContent = {
            fisica: "Donante · Persona física",
            juridica: "Donante · Persona jurídica",
            beneficiario: "Entidad beneficiaria",
            admin: "Administrador"
        }[tipo];

        const nombre = datosOriginales.nombre || "Usuario";

        perfilNombre.textContent =
            tipo === "fisica"
                ? `${nombre} ${datosOriginales.apellido}`
                : nombre;

        perfilAvatar.innerHTML = "";

        const inicial = document.createElement("span");
        inicial.textContent = nombre.charAt(0).toUpperCase();

        perfilAvatar.appendChild(inicial);

        renderizarCampos(datosOriginales, false);

        // Los administradores tienen perfil de consulta en esta versión.
        editarBtn.hidden = tipo === "admin";
        // Mostrar únicamente para entidades beneficiarias.
        agregarMailBtn.hidden = tipo !== "beneficiario";

    }


    // =========================================
    // GENERAR CAMPOS
    // =========================================

    function renderizarCampos(datos, editable) {

        camposPerfil.innerHTML = "";

        camposActuales.forEach(campo => {

            const contenedor = document.createElement("div");
            contenedor.className = "campo-perfil";

            const label = document.createElement("label");
            label.textContent = campo.label;

            const input = document.createElement("input");

            input.type = campo.tipo || "text";
            input.name = campo.key;
            input.id = `campo-${campo.key}`;

            input.value = datos[campo.key] ?? "";

            input.disabled = !editable || !campo.editable;

            if (campo.tipo === "number") {
                input.min = "1";
            }

            if (campo.tipo === "email") {
                input.placeholder = "Ingresá un correo electrónico";
            }

            if (campo.multiple && campo.key === "mail") {
                input.placeholder = "Separá los correos con comas";
            }

            contenedor.appendChild(label);
            contenedor.appendChild(input);

            camposPerfil.appendChild(contenedor);

        });

    }


    // =========================================
    // HABILITAR EDICIÓN
    // =========================================

    editarBtn.addEventListener("click", function () {

        renderizarCampos(datosOriginales, true);

        accionesPerfil.hidden = false;
        editarBtn.hidden = true;

        mensajePerfil.hidden = true;

    });


    // =========================================
    // CANCELAR EDICIÓN
    // =========================================

    cancelarBtn.addEventListener("click", function () {

        renderizarCampos(datosOriginales, false);

        accionesPerfil.hidden = true;
        editarBtn.hidden = false;

        mensajePerfil.hidden = true;

    });

    agregarMailBtn.addEventListener("click", function () {
        window.location.href = "/necesidades/agregar-mail";
    });


    // =========================================
    // OBTENER VALORES DEL FORMULARIO
    // =========================================

    function obtenerValoresFormulario() {

        const resultado = {};

        camposActuales.forEach(campo => {

            const input = formPerfil.elements.namedItem(campo.key);

            if (!input) return;

            let valor = input.value.trim();

            if (campo.key === "edad" && valor !== "") {
                valor = Number(valor);
            }

            if (campo.multiple) {
                valor = valor
                    .split(",")
                    .map(mail => mail.trim())
                    .filter(Boolean);
            }

            resultado[campo.key] = valor;

        });

        return resultado;

    }


    // =========================================
    // GUARDAR PERFIL
    // =========================================

    formPerfil.addEventListener("submit", async function (event) {

        event.preventDefault();

        const valores = obtenerValoresFormulario();
        const payload = valores;

        try {

            const respuesta = await fetch("/usuario/datos", {
                method: "PUT",
                credentials: "same-origin",
                headers: {
                    "Content-Type": "application/json"
                },
                body: JSON.stringify(payload)
            });

            const resultado = await respuesta.json();

            if (!respuesta.ok || resultado.exito === false) {
                throw new Error(resultado.mensaje || "No se pudieron guardar los cambios.");
            }

            // Actualizar datos locales.
            datosOriginales = normalizarDatos({
                ...datosOriginales,
                ...valores
            });

            renderizarCampos(datosOriginales, false);

            accionesPerfil.hidden = true;
            editarBtn.hidden = false;

            const nombre = datosOriginales.nombre || "Usuario";

            perfilNombre.textContent =
                obtenerTipoUsuario(datosOriginales) === "fisica"
                    ? `${nombre} ${datosOriginales.apellido}`
                    : nombre;

            mostrarMensaje(
                mensajePerfil,
                "Los datos de tu perfil se actualizaron correctamente.",
                "exito"
            );

        } catch (error) {

            mostrarMensaje(
                mensajePerfil,
                error.message || "Ocurrió un error al actualizar el perfil.",
                "error"
            );

        }

    });


    // =========================================
    // CAMBIAR CONTRASEÑA
    // =========================================

    const formContrasenia = document.getElementById("formContrasenia");

    const mensajeSeguridad = document.getElementById("mensajeSeguridad");

    formContrasenia.addEventListener("submit", async function (event) {

        event.preventDefault();

        const vieja = document.getElementById("viejaContrasenia").value;
        const nueva = document.getElementById("nuevaContrasenia").value;
        const confirmar = document.getElementById("confirmarContrasenia").value;

        if (nueva.length < 8) {

            mostrarMensaje(
                mensajeSeguridad,
                "La nueva contraseña debe tener al menos 8 caracteres.",
                "error"
            );

            return;
        }

        if (nueva !== confirmar) {

            mostrarMensaje(
                mensajeSeguridad,
                "Las contraseñas nuevas no coinciden.",
                "error"
            );

            return;
        }

        if (vieja === nueva) {

            mostrarMensaje(
                mensajeSeguridad,
                "La nueva contraseña debe ser diferente de la actual.",
                "error"
            );

            return;
        }

        try {

            const respuesta = await fetch("/cambio-contrasenia", {
                method: "PUT",
                credentials: "same-origin",
                headers: {
                    "Content-Type": "application/json"
                },
                body: JSON.stringify({
                    viejaContrasenia: vieja,
                    nuevaContrasenia: nueva
                })
            });

            const resultado = await respuesta.json();

            if (!respuesta.ok || resultado.exito === false) {
                throw new Error(resultado.mensaje || "No se pudo cambiar la contraseña.");
            }

            formContrasenia.reset();

            mostrarMensaje(
                mensajeSeguridad,
                resultado.mensaje || "Tu contraseña fue actualizada correctamente.",
                "exito"
            );

        } catch (error) {

            mostrarMensaje(
                mensajeSeguridad,
                error.message || "Ocurrió un error al cambiar la contraseña.",
                "error"
            );

        }

    });


    // =========================================
    // MENSAJES
    // =========================================

    function mostrarMensaje(elemento, texto, tipo) {

        elemento.textContent = texto;
        elemento.className = `perfil-mensaje ${tipo}`;
        elemento.hidden = false;

    }


    // =========================================
    // CARGAR DATOS DESDE EL BACKEND
    // =========================================

    async function cargarPerfil() {

        try {

            const respuesta = await fetch("/usuario/datos", {
                method: "GET",
                credentials: "same-origin",
                headers: {
                    "Accept": "application/json"
                }
            });

            if (!respuesta.ok) {
                throw new Error("No se pudo obtener la información del usuario.");
            }

            const datos = await respuesta.json();

            mostrarPerfil(datos);

        } catch (error) {

            camposPerfil.innerHTML = "";

            const mensaje = document.createElement("p");
            mensaje.className = "perfil-cargando";
            mensaje.textContent = error.message;

            camposPerfil.appendChild(mensaje);

            editarBtn.disabled = true;

        }

    }

    cargarPerfil();

})();