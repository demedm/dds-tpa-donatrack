package ar.edu.utn.frba.dds.server;

import ar.edu.utn.frba.dds.clients.DistribuidorSse;
import ar.edu.utn.frba.dds.controllers.AdminController;
import ar.edu.utn.frba.dds.controllers.BeneficiarioController;
import ar.edu.utn.frba.dds.controllers.DonanteController;
import ar.edu.utn.frba.dds.controllers.LogisticaController;
import ar.edu.utn.frba.dds.controllers.DonacionController;
import ar.edu.utn.frba.dds.controllers.HomeController;
import ar.edu.utn.frba.dds.controllers.NecesidadController;
import ar.edu.utn.frba.dds.controllers.RolMiddleware;
import ar.edu.utn.frba.dds.controllers.SessionController;
import ar.edu.utn.frba.dds.controllers.TelemetriaController;
import ar.edu.utn.frba.dds.controllers.PanelController;
import ar.edu.utn.frba.dds.controllers.RegistroDonacionController;
import ar.edu.utn.frba.dds.controllers.UsuariosController;
import ar.edu.utn.frba.dds.dto.UsuarioLogueado;
import ar.edu.utn.frba.dds.repositorios.JwtRepositorio;
import ar.edu.utn.frba.dds.session.Rol;
import io.javalin.Javalin;
import io.javalin.http.Context;
import io.javalin.http.ForbiddenResponse;
import io.javalin.http.RedirectResponse;

public class Router {
  public void configure(Javalin app) {
    var home = new HomeController();
    var session = new SessionController();
    var necesidadController = new NecesidadController();
    var donacionController = new DonacionController();
    var logisticaController = new LogisticaController();
    var adminController = new AdminController();
    var usuariosController = new UsuariosController();
    var panelController = new PanelController();
    var registroDonacionController = new RegistroDonacionController();
    var donanteController = new DonanteController();
    var telemetriaController = new TelemetriaController();
    var beneficiarioController = new BeneficiarioController();

    app.before(this::cargarSesion);

    // rutas publicas
    app.get("/", home::landing);
    app.get("/legal", home::mostrarLegal);

    app.before("/login", this::noAutenticados);
    app.get("/login", session::login);
    app.post("/login", session::create);
    app.get("/login?registro=exitoso", session::login);

    app.before("/registro", this::noAutenticados);
    app.get("/registro", session::mostrarRegistro);
    app.post("/registro", session::registrarUsuario);
    app.before("/registro/*", this::noAutenticados);
    app.get("/registro/persona", session::mostrarRegistroPersona);
    app.post("/registro/persona", session::registrarPersona);
    app.get("/registro/entidad", session::mostrarRegistroEntidad);
    app.post("/registro/entidad", session::registrarEntidad);


    app.get("/logout", session::logout);

    app.get("/mapa", donacionController::mostrarUbicacionDonaciones);
    app.get("/donaciones", donacionController::mostrarRegistroDonacion);
    app.post("/donaciones", donacionController::registrarDonacion);

    app.get("/donaciones-2", ctx -> {
      ctx.render("public/registro-donacion.hbs");
    });

    app.get("/entregas-satisfactorias", ctx -> ctx.render("public/entregasSatisfactorias.hbs"));


    // las dos formas: "/necesidades/*" puede no incluir "/necesidades" sola
    app.before("/necesidades", new RolMiddleware(Rol.BENEFICIARIO)::validarPermisos);
    app.before("/necesidades/*", new RolMiddleware(Rol.BENEFICIARIO)::validarPermisos);
    app.get("/necesidades", necesidadController::showNecesidades);
    app.get("/necesidades/agregar-mail", necesidadController::mostrarFormularioAgregarMail);
    app.post("/necesidades/agregar-mail", necesidadController::agregarMail);
    app.get("/necesidades/nueva", necesidadController::mostrarFormularioCrear);
    app.get("/necesidades/{id}", necesidadController::showNecesidad);
    app.post("/necesidades", necesidadController::crearNecesidadConPeticiones);
    app.post("/necesidades/nueva/filtrar", necesidadController::filtrarCategoria);
    app.post("/necesidades/{id}/adjuntos", necesidadController::subirAdjunto);
    app.post("/necesidades/nueva/agregar-item", necesidadController::agregarItemBorrador);
    app.post("/necesidades/nueva/quitar-item/{index}", necesidadController::quitarItemBorrador);
    app.before("/donaciones-asignadas", new RolMiddleware(Rol.BENEFICIARIO)::validarPermisos);
    app.get("/donaciones-asignadas", beneficiarioController::donacionesAsignadas);


    // las rutas comentadas son para poder ver las vistas sin loggear
    app.before("/usuarios/*", this::autenticados);
    app.before("/cambio-contraseña", this::autenticados);
    app.put("/cambio-contrasenia", session::cambiarContrasenia);
    app.before("/usuarios/*", new RolMiddleware(Rol.BENEFICIARIO)::validarPermisos);
    app.get("/usuarios/entregas-en-curso", logisticaController::entregasEnCurso);

    app.before("/admin/*", session::validarAutenticacion);
    app.before("/admin/*", new RolMiddleware(Rol.ADMIN)::validarPermisos);

    app.get("/admin/panel", panelController::mostrar);

    app.before("/ubicaciones/stream", ctx -> {
      String token = ctx.cookie("session");

      if (token == null || token.isBlank()) {
        ctx.status(401);
        ctx.skipRemainingHandlers();
        return;
      }

      try {
        UsuarioLogueado usuario =
            JwtRepositorio.Instance.obtenerUsuario(token);

        ctx.attribute("usuarioLogueado", usuario);

      } catch (Exception e) {
        ctx.status(401);
        ctx.skipRemainingHandlers();
      }
    });
    app.sse("/ubicaciones/stream", telemetriaController::agregarCliente);
    app.get("/admin/logistica", logisticaController::mostrarCamiones);
    app.get("/admin/logistica/camion/{id}/panel", logisticaController::mostrarPanelCamion);
    app.get("/admin/logistica/entregas-en-curso", logisticaController::entregasEnCursoAdmin);
    app.get("/logistica/deposito", logisticaController::obtenerDeposito);   // ?id= opcional sin id devuelve el deposito ppal
    app.post("/admin/logistica/deposito", logisticaController::guardarDeposito);
    app.get("/admin/logistica/depositos", logisticaController::listarDepositos);
    // app.get("/admin/logistica/ubicaciones", logisticaController::ubicacionesAdmin);

    app.post("/admin/logistica/planificar", logisticaController::iniciarPlanificacion);

    app.get("/admin/donaciones/nueva", registroDonacionController::mostrar);
    app.get("/admin/donantes/buscar", adminController::buscarDonantes);
    app.get("/admin/donaciones", adminController::mostrarDonaciones);
    app.get("/admin/usuarios", usuariosController::mostrar);

    app.post("/admin/donaciones/{id}/asignacion", adminController::asignarDonacion);
    app.post("/admin/donaciones/vencidas",adminController::marcarVencidas);

    app.get("/admin/camiones/nuevo", logisticaController::mostrarFormCamion);
    app.post("/admin/camiones/nuevo", logisticaController::registrarCamion);

    app.post("/admin/donaciones", registroDonacionController::registrar);
    app.get("/admin/registro", session::mostrarRegistroAdmin);
    app.post("/admin/registro", session::registrarUsuario);
    app.post("/admin/donantes/importar", adminController::importarDonantesDesdeCsv);

    app.before("/donante/*", new RolMiddleware(Rol.DONANTE)::validarPermisos);
    app.get("/usuario/donaciones",donacionController::verDonaciones);
    app.get("/usuario/mapa", donanteController::mostrarMapa);
    app.get("/donante/depositos", logisticaController::obtenerDepositos);

    app.get("/usuario", ctx -> {
      var middle = new RolMiddleware(Rol.BENEFICIARIO);
      middle.agregarRol(Rol.DONANTE);
      try {
        middle.validarPermisos(ctx);
      } catch (ForbiddenResponse e) {
        System.err.println(e.getMessage());
        return;
      }
    });
    app.get("/usuario/logistica/entregas-en-curso", logisticaController::entregasEnCurso);
    app.get("/usuario/perfil", session::verPerfil);
    app.get("/usuario/datos", session::obtenerDatosUsuario);
    app.put("/usuario/datos", session::modificarDatosUsuario);

  }

  private void cargarSesion(Context ctx) {
    String token = ctx.cookie("session");
    if (token == null || token.isBlank()) {
      return;
    }
    try {
      ctx.attribute("usuarioLogueado", JwtRepositorio.Instance.obtenerUsuario(token));
    } catch (Exception e) {
      // vencido, firma inválida o rol desconocido: se borra la cookie y se sigue como visitante
      System.err.println("Sesión descartada: " + e.getMessage());
      ctx.header("Set-Cookie", "session=; Path=/; Max-Age=0; HttpOnly; SameSite=Lax");
      return;
    }
  }

  private void noAutenticados(Context ctx) {
    if (ctx.attribute("usuarioLogueado") != null) {
      ctx.redirect("/");
    }
  }

  private void autenticados(Context ctx) {
    if (ctx.attribute("usuarioLogueado") == null) {
      ctx.redirect("/login");
    }
  }
}
