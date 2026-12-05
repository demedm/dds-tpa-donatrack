// Pantalla "Registrar donación" del administrador.
// - busca al donante mientras se escribe (trae pocas coincidencias, no toda la lista)
// - arma los artículos y muestra solo los campos que corresponden a la categoría
// - valida antes de enviar y avisa junto a cada campo
// El servidor vuelve a controlar todo: esto ayuda a cargar bien, no reemplaza esa validación.
(() => {
    'use strict';

    const MAX_ARTICULOS = 30;
    const MAX_DESCRIPCION = 200;
    const MAX_CANTIDAD = 100000;

    const $ = (selector, raiz = document) => raiz.querySelector(selector);
    const $$ = (selector, raiz = document) => Array.from(raiz.querySelectorAll(selector));

    const formulario = $('#formRegistro');
    if (!formulario) return;

    const leerJson = (id) => {
        const nodo = document.getElementById(id);
        if (!nodo) return null;
        try { return JSON.parse(nodo.textContent); } catch (e) { return null; }
    };

    const catalogo = leerJson('datosCatalogo') || [];
    const previos = leerJson('datosPrevios');

    const lista = $('#listaArticulos');
    const plantilla = $('#plantillaArticulo');
    const botonAgregar = $('#agregarArticulo');
    const ayudaLimite = $('#ayudaLimite');

    let contador = 0;       // cada artículo tiene un número de campo distinto
    let enviando = false;

    const hoy = () => {
        const d = new Date();
        const dos = (n) => String(n).padStart(2, '0');
        return d.getFullYear() + '-' + dos(d.getMonth() + 1) + '-' + dos(d.getDate());
    };

    const categoriaDe = (clave) => catalogo.find((c) => c.clave === clave) || null;
    const subcategoriaDe = (categoria, nombre) =>
        categoria ? categoria.subcategorias.find((s) => s.nombre === nombre) || null : null;

    const unidadEnPalabras = (unidad) => ({
        UNIDADES: 'unidades', KILOGRAMOS: 'kilogramos', LITROS: 'litros'
    }[unidad] || unidad.toLowerCase());

    const mostrarError = (nodo, mensaje, campo) => {
        if (!nodo) return;
        nodo.textContent = mensaje || '';
        nodo.hidden = !mensaje;
        if (campo) {
            if (mensaje) campo.setAttribute('aria-invalid', 'true');
            else campo.removeAttribute('aria-invalid');
        }
    };

    // ===================== artículos =====================
    const campoDe = (articulo, nombre) => $('[data-campo="' + nombre + '"]', articulo);
    const errorDe = (articulo, nombre) => $('[data-error="' + nombre + '"]', articulo);
    const articulos = () => $$('.articulo', lista);

    const valoresDe = (articulo) => {
        const estado = $('[data-campo="estadoUso"]:checked', articulo);
        return {
            categoria: campoDe(articulo, 'categoria').value,
            subcategoria: campoDe(articulo, 'subcategoria').value,
            cantidad: campoDe(articulo, 'cantidad').value.trim(),
            fechaVencimiento: campoDe(articulo, 'fechaVencimiento').value,
            estadoUso: estado ? estado.value : '',
            descripcion: campoDe(articulo, 'descripcion').value.trim()
        };
    };

    // numera los artículos y decide si se puede agregar o quitar
    const renumerar = () => {
        const todos = articulos();
        todos.forEach((articulo, i) => {
            $('.articulo-numero', articulo).textContent = i + 1;
            $('.boton-quitar', articulo).hidden = todos.length === 1;
        });
        const lleno = todos.length >= MAX_ARTICULOS;
        botonAgregar.disabled = lleno;
        ayudaLimite.textContent = lleno
            ? 'Llegaste al máximo de ' + MAX_ARTICULOS + ' artículos. Registrá esta donación y cargá otra.'
            : '';
    };

    const llenarCategorias = (select) => {
        select.innerHTML = '';
        const inicial = new Option('Elegí una categoría', '', true, true);
        inicial.disabled = true;
        select.add(inicial);
        catalogo.forEach((c) => select.add(new Option(c.nombre, c.clave)));
    };

    const alCambiarSubcategoria = (articulo) => {
        const categoria = categoriaDe(campoDe(articulo, 'categoria').value);
        const sub = subcategoriaDe(categoria, campoDe(articulo, 'subcategoria').value);
        const cantidad = campoDe(articulo, 'cantidad');

        campoDe(articulo, 'unidad').value = sub ? sub.unidad : '';
        $('[data-unidad]', articulo).textContent = sub ? unidadEnPalabras(sub.unidad) : 'Elegí la subcategoría';

        // las unidades se cuentan de a una; el resto admite hasta 2 decimales
        const enteras = !!sub && sub.unidad === 'UNIDADES';
        cantidad.step = enteras ? '1' : '0.01';
        cantidad.min = enteras ? '1' : '0.01';
    };

    // según la categoría, el bien se registra con vencimiento o con estado de uso
    const alCambiarCategoria = (articulo, conservar) => {
        const categoria = categoriaDe(campoDe(articulo, 'categoria').value);
        const selectSub = campoDe(articulo, 'subcategoria');

        selectSub.innerHTML = '';
        const inicial = new Option(categoria ? 'Elegí una subcategoría' : 'Primero elegí la categoría', '', true, true);
        inicial.disabled = true;
        selectSub.add(inicial);
        if (categoria) categoria.subcategorias.forEach((s) => selectSub.add(new Option(s.nombre, s.nombre)));
        selectSub.disabled = !categoria;

        const conEstado = !!(categoria && categoria.conEstado);
        $('[data-grupo="vencimiento"]', articulo).hidden = !categoria || conEstado;
        $('[data-grupo="estado"]', articulo).hidden = !categoria || !conEstado;
        if (!conservar) {
            campoDe(articulo, 'fechaVencimiento').value = '';
            $$('[data-campo="estadoUso"]', articulo).forEach((r) => { r.checked = false; });
        }
        errorDe(articulo, 'fechaVencimiento').hidden = true;
        errorDe(articulo, 'estadoUso').hidden = true;

        alCambiarSubcategoria(articulo);
    };

    // devuelve cuántos errores tiene el artículo y los muestra junto a cada campo
    const validarArticulo = (articulo) => {
        const v = valoresDe(articulo);
        const categoria = categoriaDe(v.categoria);
        const sub = subcategoriaDe(categoria, v.subcategoria);
        const numero = Number(v.cantidad.replace(',', '.'));
        const errores = {};

        if (!categoria) errores.categoria = 'Elegí una categoría.';
        if (categoria && !sub) errores.subcategoria = 'Elegí una subcategoría de la lista.';

        if (v.cantidad === '') errores.cantidad = 'Ingresá la cantidad.';
        else if (!/^\d+([.,]\d+)?$/.test(v.cantidad) || numero <= 0) errores.cantidad = 'La cantidad tiene que ser un número mayor a 0.';
        else if (numero > MAX_CANTIDAD) errores.cantidad = 'La cantidad no puede superar 100.000.';
        else if (!/^\d+([.,]\d{1,2})?$/.test(v.cantidad)) errores.cantidad = 'La cantidad admite hasta 2 decimales.';
        else if (sub && sub.unidad === 'UNIDADES' && !Number.isInteger(numero)) errores.cantidad = 'Las unidades se cuentan en números enteros.';

        if (categoria && categoria.conEstado) {
            if (!v.estadoUso) errores.estadoUso = 'Indicá si está nuevo o usado.';
        } else if (categoria) {
            if (!v.fechaVencimiento) errores.fechaVencimiento = 'Ingresá la fecha de vencimiento.';
            else if (v.fechaVencimiento < hoy()) errores.fechaVencimiento = 'La fecha ya pasó: no se puede registrar un bien vencido.';
        }

        if (!v.descripcion) errores.descripcion = 'Escribí una descripción.';
        else if (v.descripcion.length > MAX_DESCRIPCION) errores.descripcion = 'Máximo ' + MAX_DESCRIPCION + ' caracteres.';

        ['categoria', 'subcategoria', 'cantidad', 'fechaVencimiento', 'estadoUso', 'descripcion'].forEach((nombre) => {
            const campo = nombre === 'estadoUso' ? $('[role="radiogroup"]', articulo) : campoDe(articulo, nombre);
            mostrarError(errorDe(articulo, nombre), errores[nombre], campo);
        });
        return Object.keys(errores).length;
    };

    // pone valores en un artículo (al volver a mostrar el formulario con errores del servidor)
    const cargarDatos = (articulo, datos) => {
        if (datos.categoria && categoriaDe(datos.categoria)) {
            campoDe(articulo, 'categoria').value = datos.categoria;
            alCambiarCategoria(articulo, true);
        }
        const selectSub = campoDe(articulo, 'subcategoria');
        if (datos.subcategoria && Array.from(selectSub.options).some((o) => o.value === datos.subcategoria)) {
            selectSub.value = datos.subcategoria;
            alCambiarSubcategoria(articulo);
        }
        campoDe(articulo, 'cantidad').value = datos.cantidad || '';
        campoDe(articulo, 'fechaVencimiento').value = datos.fechaVencimiento || '';
        $$('[data-campo="estadoUso"]', articulo).forEach((r) => { r.checked = r.value === datos.estadoUso; });
        campoDe(articulo, 'descripcion').value = datos.descripcion || '';
    };

    const agregarArticulo = (datos) => {
        if (articulos().length >= MAX_ARTICULOS) return null;

        const articulo = plantilla.content.firstElementChild.cloneNode(true);
        const indice = contador++;

        $$('[data-campo]', articulo).forEach((campo) => {
            const nombre = campo.dataset.campo;
            campo.name = 'articulos[' + indice + '][' + nombre + ']';
            campo.id = nombre + '-' + indice + (campo.type === 'radio' ? '-' + campo.value : '');
        });
        $$('[data-para]', articulo).forEach((etiqueta) => {
            etiqueta.setAttribute('for', etiqueta.dataset.para + '-' + indice);
        });
        campoDe(articulo, 'fechaVencimiento').min = hoy();

        llenarCategorias(campoDe(articulo, 'categoria'));
        alCambiarCategoria(articulo, false);
        lista.appendChild(articulo);

        const alEditar = () => mostrarError($('#errorFormulario'), '');   // el cartel de "datos para corregir" ya no vale

        campoDe(articulo, 'categoria').addEventListener('change', () => {
            alCambiarCategoria(articulo, false);
            errorDe(articulo, 'categoria').hidden = true;
            campoDe(articulo, 'categoria').removeAttribute('aria-invalid');
            alEditar();
        });
        campoDe(articulo, 'subcategoria').addEventListener('change', () => {
            alCambiarSubcategoria(articulo);
            errorDe(articulo, 'subcategoria').hidden = true;
            campoDe(articulo, 'subcategoria').removeAttribute('aria-invalid');
            alEditar();
        });
        ['cantidad', 'fechaVencimiento', 'descripcion'].forEach((nombre) => {
            const campo = campoDe(articulo, nombre);
            campo.addEventListener('input', () => {
                errorDe(articulo, nombre).hidden = true;
                campo.removeAttribute('aria-invalid');
                alEditar();
            });
            campo.addEventListener('blur', () => validarArticulo(articulo));
        });
        $$('[data-campo="estadoUso"]', articulo).forEach((radio) => {
            radio.addEventListener('change', () => {
                errorDe(articulo, 'estadoUso').hidden = true;
                $('[role="radiogroup"]', articulo).removeAttribute('aria-invalid');
                alEditar();
            });
        });
        $('.boton-quitar', articulo).addEventListener('click', () => {
            if (articulos().length === 1) return;
            articulo.remove();
            renumerar();
        });

        if (datos) cargarDatos(articulo, datos);
        renumerar();
        return articulo;
    };

    botonAgregar.addEventListener('click', () => {
        const nuevo = agregarArticulo(null);
        if (nuevo) {
            nuevo.scrollIntoView({ behavior: 'smooth', block: 'center' });
            campoDe(nuevo, 'categoria').focus({ preventScroll: true });
        }
    });

    // ===================== donante =====================
    const campoDonante = $('#buscarDonante');
    const donanteId = $('#donanteId');
    const resultados = $('#resultadosDonante');
    const ayudaDonante = $('#ayudaDonante');
    let espera;
    let pedido = 0;

    const cerrarResultados = () => { resultados.hidden = true; resultados.innerHTML = ''; };

    const elegirDonante = (donante) => {
        donanteId.value = donante.id;
        campoDonante.value = donante.nombre;
        ayudaDonante.textContent = 'Donante elegido. Si querés cambiarlo, escribí otro nombre.';
        mostrarError($('#errorDonante'), '', campoDonante);
        mostrarError($('#errorFormulario'), '');
        cerrarResultados();
    };

    const mostrarResultados = (donantes) => {
        resultados.innerHTML = '';
        if (donantes.length === 0) {
            const vacio = document.createElement('li');
            vacio.className = 'sin-resultados';
            vacio.textContent = 'Ningún donante coincide con la búsqueda.';
            resultados.appendChild(vacio);
        }
        donantes.forEach((d) => {
            const item = document.createElement('li');
            const boton = document.createElement('button');
            boton.type = 'button';
            boton.textContent = d.nombre;
            if (d.mail) {
                const mail = document.createElement('small');
                mail.textContent = d.mail;
                boton.appendChild(mail);
            }
            boton.addEventListener('click', () => elegirDonante(d));
            item.appendChild(boton);
            resultados.appendChild(item);
        });
        resultados.hidden = false;
    };

    campoDonante.addEventListener('input', () => {
        donanteId.value = '';          // si cambia el texto, hay que volver a elegir
        clearTimeout(espera);
        const texto = campoDonante.value.trim();
        if (texto.length < 2) {
            ayudaDonante.textContent = 'Escribí al menos 2 letras y elegí al donante de la lista.';
            cerrarResultados();
            return;
        }
        ayudaDonante.textContent = 'Elegí al donante de la lista.';
        espera = setTimeout(async () => {
            const numero = ++pedido;
            try {
                const r = await fetch('/admin/donantes/buscar?q=' + encodeURIComponent(texto));
                if (!r.ok) throw new Error();
                const datos = await r.json();
                if (numero === pedido) mostrarResultados(datos);   // ignora respuestas viejas
            } catch (e) {
                ayudaDonante.textContent = 'No se pudo buscar donantes. Probá de nuevo.';
            }
        }, 250);
    });

    document.addEventListener('click', (e) => {
        if (!e.target.closest('.campo-donante')) cerrarResultados();
    });
    campoDonante.addEventListener('keydown', (e) => { if (e.key === 'Escape') cerrarResultados(); });

    // ===================== envío =====================
    // Enter dentro de un campo no envía el formulario (se enviaba sin querer a medio cargar)
    formulario.addEventListener('keydown', (e) => {
        if (e.key === 'Enter' && e.target.matches('input:not([type="submit"])')) e.preventDefault();
    });

    formulario.addEventListener('submit', (e) => {
        let cantidadErrores = 0;
        let primero = null;

        if (!donanteId.value) {
            mostrarError($('#errorDonante'), 'Elegí un donante de la lista.', campoDonante);
            cantidadErrores++;
            primero = campoDonante;
        }
        articulos().forEach((articulo) => {
            const errores = validarArticulo(articulo);
            if (errores > 0) {
                cantidadErrores += errores;
                if (!primero) primero = $('[aria-invalid="true"]', articulo) || articulo;
            }
        });

        if (cantidadErrores > 0) {
            e.preventDefault();
            mostrarError($('#errorFormulario'),
                'Hay ' + cantidadErrores + (cantidadErrores === 1 ? ' dato' : ' datos') + ' para corregir. Están marcados en rojo.');
            primero.scrollIntoView({ behavior: 'smooth', block: 'center' });
            if (primero.focus) primero.focus({ preventScroll: true });
            return;
        }

        // evita enviar dos veces la misma donación si se toca el botón de nuevo
        if (enviando) { e.preventDefault(); return; }
        enviando = true;
        setTimeout(() => {
            $$('button[type="submit"]', formulario).forEach((b) => { b.disabled = true; });
            $('#botonRegistrar').textContent = 'Registrando…';
        }, 0);
    });

    // ===================== arranque =====================
    if (previos && Array.isArray(previos.articulos) && previos.articulos.length > 0) {
        previos.articulos.forEach((datos) => agregarArticulo(datos));
    } else {
        agregarArticulo(null);
    }
})();
