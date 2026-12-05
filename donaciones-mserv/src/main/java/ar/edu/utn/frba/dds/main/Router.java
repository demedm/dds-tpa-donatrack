package ar.edu.utn.frba.dds.main;

import ar.edu.utn.frba.dds.controllers.EstadoEntregaController;
import ar.edu.utn.frba.dds.controllers.DonanteController;
import ar.edu.utn.frba.dds.controllers.HomeController;
import ar.edu.utn.frba.dds.controllers.NecesidadController;
import ar.edu.utn.frba.dds.controllers.autenticacion.AuthController;
import ar.edu.utn.frba.dds.repositories.DonanteRepository;
import ar.edu.utn.frba.dds.repositories.autenticacion.JwtRepositorio;
import ar.edu.utn.frba.dds.tareas.NotificarInactivos;
import io.github.flbulgarelli.jpa.extras.simple.WithSimplePersistenceUnit;
import io.javalin.Javalin;

import java.io.IOException;

public class Router {
  public void configure(Javalin app) throws IOException, InterruptedException {
    app.before(FiltroAutenticacion::exigir);
    // libera la memoria y la conexión del hilo al terminar cada pedido: sin esto, el hilo sigue
    // viendo copias viejas de los datos (por ejemplo, una donación ya asignada que figura en depósito)
    app.after(ctx -> WithSimplePersistenceUnit.dispose());

      NecesidadController necesidadController = new NecesidadController();
      HomeController homeController = new HomeController();
      AuthController authController = new AuthController();
      DonanteController donanteController = new DonanteController();
      EstadoEntregaController estadoEntregaController = new EstadoEntregaController();

    app.post("/auth/login", authController::login);
    app.post("/auth/registro", authController::registro);

    app.before("/donantes/importar", ctx -> {
      String authHeader = ctx.header("Authorization");
      if (authHeader == null || !authHeader.startsWith("Bearer ")) {
        throw new io.javalin.http.UnauthorizedResponse("Falta el token de autenticación");
      }

      String token = authHeader.substring(7);
      try {
        String rol = JwtRepositorio.Instance.obtenerRol(token);
        if (!"ADMIN".equals(rol)) {
          throw new io.javalin.http.ForbiddenResponse("Solo un administrador puede importar donantes");
        }
      } catch (io.javalin.http.HttpResponseException e) {
        throw e;
      } catch (Exception e) {
        throw new io.javalin.http.UnauthorizedResponse("Token inválido o expirado");
      }
    });

    app.post("/donantes/importar", donanteController::importarDonantesDesdeCsv);
    // app.put("/donaciones/{id}/estado", estadoEntregaController::cambiarEstado);
    //Vistas

    // LIMPIEZA-VISTAS-VIEJAS: la página de inicio del servicio era del boceto anterior al cliente liviano.
    // app.get("/home", homeController::index);
    //
    // app.get("/", ctx -> ctx.redirect("/home"));

    app.post("/necesidades/",necesidadController::crear);
    app.post("/necesidades/{id}/peticiones/",necesidadController::agregarPeticion);
    app.post("/necesidades/{id}/adjuntos", necesidadController::subirAdjunto);

    app.get("/necesidades/recurrentes", ctx ->
        ctx.json(necesidadController.showNecesidadesRecurrentes()));
      app.get("/necesidades", necesidadController::showNecesidades);
      app.get("/necesidades/{id}",necesidadController :: showNecesidad);

    /*
      app.get("/test-cron", ctx -> {
    NecesidadController controller = new NecesidadController();
    controller.actualizarVencidas();
    ctx.result("Cron ejecutado manualmente");

    });

    app.post("/tareas/notificar-inactivos", ctx -> {
      int dias = ctx.queryParam("dias") != null ? Integer.parseInt(ctx.queryParam("dias")) : 20;
      ctx.json(NotificarInactivos.ejecutar(dias));
    });
     */

  }
}