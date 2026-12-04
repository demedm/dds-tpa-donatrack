
(function () {
    var contenedor = document.getElementById('mapa');
    if (!contenedor) return;

    var mapa = L.map(contenedor).setView([-34.6037, -58.3816], 11);

    L.tileLayer('https://tile.openstreetmap.org/{z}/{x}/{y}.png', {
        attribution: '&copy; <a href="https://www.openstreetmap.org/copyright">OpenStreetMap</a> contributors',
        maxZoom: 19
    }).addTo(mapa);

    // ==========================================
    // CAPAS Y MARCADORES
    // ==========================================

    var capaEntregas = L.layerGroup().addTo(mapa);
    var capaCamiones = L.layerGroup().addTo(mapa);

    // Marcadores de camiones identificados por patente.
    var marcadoresCamiones = {};

    var primeraCarga = true;
    var hayEntregas = false;

    function $(id) {
        return document.getElementById(id);
    }

    function setVal(id, valor) {
        var el = $(id);
        if (el) el.value = valor == null ? '' : valor;
    }

    function esc(s) {
        return String(s == null ? '' : s).replace(/[&<>"']/g, function (c) {
            return {
                '&': '&amp;',
                '<': '&lt;',
                '>': '&gt;',
                '"': '&quot;',
                "'": '&#39;'
            }[c];
        });
    }

    // ==========================================
    // ENTREGAS
    // ==========================================

    async function cargarEntregas() {
        try {
            var resp = await fetch(contenedor.dataset.url, {
                headers: {
                    'Accept': 'application/json'
                },
                cache: 'no-store'
            });

            if (resp.status === 401) {
                window.location.href = '/login';
                return;
            }

            if (!resp.ok) {
                throw new Error('HTTP ' + resp.status);
            }

            var entregas = await resp.json();

            capaEntregas.clearLayers();

            var puntos = [];

            entregas.forEach(function (e) {
                var lat = Number(e.latitudCamion);
                var lng = Number(e.longitudCamion);

                if (Number.isFinite(lat) && Number.isFinite(lng)) {
                    var p = [lat, lng];
                    puntos.push(p);

                    L.marker(p)
                        .addTo(capaEntregas)
                        .bindPopup(
                            '<b>Camión en camino</b><br>Entrega #' + esc(e.id) +
                            '<br>Donación #' + esc(e.donacionId) +
                            '<br>Destino: ' + esc(e.direccion)
                        );
                }
            });

            hayEntregas = puntos.length > 0;

            if (primeraCarga && hayEntregas) {
                mapa.fitBounds(puntos, {
                    padding: [30, 30],
                    maxZoom: 14
                });
            }

            primeraCarga = false;

        } catch (err) {
            console.error('No se pudieron cargar las entregas en curso', err);
        }
    }

    cargarEntregas();

    // ==========================================
    // UBICACIONES DE CAMIONES EN TIEMPO REAL
    // SSE
    // ==========================================

    var conexionSSE = null;

    function escucharUbicaciones() {
        if (!window.EventSource) {
            console.error('El navegador no soporta Server-Sent Events.');
            return;
        }

        conexionSSE = new EventSource(
            '/ubicaciones/stream'
        );

        conexionSSE.addEventListener('ubicacion', function (event) {
            try {
                var ubicacion = JSON.parse(event.data);

                console.log('UBICACIÓN RECIBIDA:', ubicacion);

                console.log('LLAMANDO A actualizarMarcadorCamion');

                actualizarMarcadorCamion(ubicacion);

            } catch (err) {
                console.error(
                    'No se pudo interpretar la ubicación recibida',
                    err
                );
            }
        });

        conexionSSE.addEventListener('conexion', function (event) {
            console.log('Conectado al seguimiento de camiones');
        });

        conexionSSE.onerror = function (err) {
            console.warn(
                'Se interrumpió la conexión SSE. El navegador intentará reconectar.',
                err
            );
        };
    }

    function actualizarMarcadorCamion(ubicacion) {
        console.log('ENTRÓ A actualizarMarcadorCamion');

        console.log('Coordenadas que recibe Leaflet:', [
            ubicacion.latitud,
            ubicacion.longitud
        ]);

        var patente = ubicacion.patente;
        var lat = Number(ubicacion.latitud);
        var lng = Number(ubicacion.longitud);

        if (!patente ||
            !Number.isFinite(lat) ||
            !Number.isFinite(lng)) {
            console.warn('Ubicación inválida:', ubicacion);
            return;
        }

        var posicion = [lat, lng];

        if (marcadoresCamiones[patente]) {
            // El marcador ya existe: actualizamos su posición.
            marcadoresCamiones[patente].setLatLng(posicion);

            console.log(
                'Marcador actualizado:',
                patente,
                marcadoresCamiones[patente].getLatLng()
            );

        } else {
            // Primera ubicación recibida para este camión.
            marcadoresCamiones[patente] = L.marker(posicion)
                .addTo(capaCamiones)
                .bindPopup('<b>Camión: ' + esc(patente) + '</b>');

            console.log(
                'Marcador creado:',
                patente,
                marcadoresCamiones[patente].getLatLng()
            );
        }

        // Si todavía no hay entregas, centramos el mapa
        // en la primera ubicación de un camión.
        if (!hayEntregas && primeraCarga) {
            mapa.setView(posicion, 13);
            primeraCarga = false;
        }
    }

    // Iniciamos una única conexión SSE.
    escucharUbicaciones();

    // ==========================================
    // DEPÓSITOS
    // ==========================================

    var depId = null;
    var marcadorDeposito = null;

    var depIcon = L.divIcon({
        className: 'marcador-deposito',
        html: '🏭',
        iconSize: [30, 30]
    });

    function ponerDeposito(lat, lng, popup) {
        if (marcadorDeposito) {
            marcadorDeposito.setLatLng([lat, lng]);
        } else {
            marcadorDeposito = L.marker([lat, lng], {
                icon: depIcon,
                zIndexOffset: 1000
            }).addTo(mapa);
        }

        marcadorDeposito.unbindPopup();

        if (popup) {
            marcadorDeposito.bindPopup(popup);
        }
    }

    async function cargarDeposito() {
        try {
            var r = await fetch('/logistica/deposito', {
                headers: {
                    'Accept': 'application/json'
                },
                cache: 'no-store'
            });

            if (!r.ok) return;

            var d = await r.json();

            if (!d.configurado) return;

            depId = d.id;

            setVal('depNombre', d.nombre);
            setVal('depDireccion', d.direccion);
            setVal('depLat', d.latitud);
            setVal('depLng', d.longitud);

            ponerDeposito(
                d.latitud,
                d.longitud,
                '<b>' + esc(d.nombre || 'Depósito principal') +
                '</b><br>' + esc(d.direccion)
            );

            // Si no hay entregas ni ubicaciones de camiones,
            // centramos el mapa en el depósito.
            if (!hayEntregas &&
                Object.keys(marcadoresCamiones).length === 0) {

                mapa.setView([d.latitud, d.longitud], 13);
            }

        } catch (e) {
            console.error('No se pudo cargar el depósito', e);
        }
    }

    // Permite volver a cargarlo si el panel se reemplaza por innerHTML.
    window.cargarDeposito = cargarDeposito;

    // Clic en el mapa: completa coordenadas
    // solamente si el panel de edición está abierto.
    mapa.on('click', function (ev) {
        var box = $('depositoBox');

        if (!box || !box.open) return;

        setVal('depLat', ev.latlng.lat.toFixed(6));
        setVal('depLng', ev.latlng.lng.toFixed(6));

        ponerDeposito(ev.latlng.lat, ev.latlng.lng);
    });

    // ==========================================
    // EVENTOS DE EDICIÓN DEL DEPÓSITO
    // ==========================================

    document.addEventListener('click', async function (ev) {

        // BUSCAR DIRECCIÓN
        if (ev.target.closest('#depBuscar')) {
            var msg = $('depMsg');
            var dir = $('depDireccion');

            if (!dir || !msg) return;

            var q = dir.value.trim();

            if (!q) return;

            try {
                var r = await fetch(
                    'https://nominatim.openstreetmap.org/search?format=json&limit=1&countrycodes=ar&q=' +
                    encodeURIComponent(q)
                );

                var res = await r.json();

                if (!res.length) {
                    msg.textContent = 'No se encontró la dirección.';
                    return;
                }

                var lat = parseFloat(res[0].lat);
                var lng = parseFloat(res[0].lon);

                setVal('depLat', lat.toFixed(6));
                setVal('depLng', lng.toFixed(6));

                ponerDeposito(lat, lng);

                mapa.setView([lat, lng], 15);

                msg.textContent = 'Revisá que el punto sea correcto y guardá.';

            } catch (e) {
                msg.textContent = 'No se pudo buscar la dirección.';
            }
        }

        // GUARDAR DEPÓSITO
        if (ev.target.closest('#depGuardar')) {
            var msg2 = $('depMsg');

            if (!$('depNombre') || !msg2) return;

            var body = {
                id: depId,
                nombre: $('depNombre').value.trim(),
                direccion: $('depDireccion').value.trim(),
                latitud: parseFloat($('depLat').value),
                longitud: parseFloat($('depLng').value),
                principal: true
            };

            if (!body.nombre || !body.direccion) {
                msg2.textContent = 'Completá nombre y dirección.';
                return;
            }

            if (isNaN(body.latitud) || isNaN(body.longitud)) {
                msg2.textContent = 'Faltan las coordenadas.';
                return;
            }

            try {
                var r2 = await fetch('/admin/logistica/deposito', {
                    method: 'POST',
                    headers: {
                        'Content-Type': 'application/json',
                        'Accept': 'application/json'
                    },
                    body: JSON.stringify(body)
                });

                if (r2.status === 401) {
                    window.location.href = '/login';
                    return;
                }

                if (r2.status === 403) {
                    msg2.textContent = 'No tenés permisos para guardar.';
                    return;
                }

                if (!r2.ok) {
                    throw new Error('HTTP ' + r2.status);
                }

                var saved = await r2.json();

                depId = saved.id;

                msg2.textContent = 'Depósito guardado.';

                ponerDeposito(
                    body.latitud,
                    body.longitud,
                    '<b>' + esc(body.nombre) +
                    '</b><br>' + esc(body.direccion)
                );

            } catch (e) {
                console.error('Error al guardar el depósito:', e);
                msg2.textContent = 'No se pudo guardar.';
            }
        }
    });

    // Carga inicial del depósito.
    cargarDeposito();

})();
