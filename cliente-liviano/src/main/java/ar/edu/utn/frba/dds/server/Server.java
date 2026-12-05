package ar.edu.utn.frba.dds.server;

import ar.edu.utn.frba.dds.clients.GrpcClientImplementation.GrpcClientAuthImplementation;
import ar.edu.utn.frba.dds.clients.GrpcClientImplementation.GrpcClientCamionImplementation;
import ar.edu.utn.frba.dds.clients.GrpcClientImplementation.GrpcClientGestionDonacionesImplementation;
import ar.edu.utn.frba.dds.clients.GrpcClientImplementation.GrpcClientLogisticaImplementation;
import ar.edu.utn.frba.dds.clients.GrpcClientImplementation.GrpcClientMonitoreoImplementation;
import ar.edu.utn.frba.dds.clients.GrpcClientImplementation.GrpcClientNecesidadImplementation;
import ar.edu.utn.frba.dds.clients.GrpcClientImplementation.GrpcClientPlaniImplementation;
import ar.edu.utn.frba.dds.clients.GrpcClientImplementation.GrpcClientRutaImplementation;
import ar.edu.utn.frba.dds.clients.GrpcClientImplementation.GrpcClientUsuarioImplementation;
import ar.edu.utn.frba.dds.server.templates.JavalinRenderer;
import io.javalin.Javalin;
import io.javalin.config.JavalinConfig;
import ar.edu.utn.frba.dds.server.templates.JavalinHandlebars;

public class Server {
  private static GrpcClientCamionImplementation clientCamiones;
  private static GrpcClientGestionDonacionesImplementation gestionDonaciones;
  private static GrpcClientAuthImplementation clientAuth;
  private static GrpcClientLogisticaImplementation clientLogistica;
  private static GrpcClientNecesidadImplementation clientNecesidad;
  private static GrpcClientPlaniImplementation clientPlanificacion;
  private static GrpcClientRutaImplementation clientRuta;
  private static GrpcClientMonitoreoImplementation clientMonitoreo =
      new GrpcClientMonitoreoImplementation();
  private static GrpcClientUsuarioImplementation clientUsuario;

  private static void initializeStaticFiles(JavalinConfig config) {
    config.staticFiles.add(staticFileConfig -> {
      staticFileConfig.hostedPath = "/assets";
      staticFileConfig.directory = "/assets";
    });
  }

  public void start() {
    var app = Javalin.create(config -> {
      initializeStaticFiles(config);
      initializeTemplating(config);
    });
    iniciaClientesGrpc();
    new Router().configure(app);
    app.start(9000);
    Runtime.getRuntime().addShutdownHook(new Thread(this::finalizarClientes));
  }

  private void initializeTemplating(JavalinConfig config) {
    config.fileRenderer(
        new JavalinRenderer().register("hbs", new JavalinHandlebars())
    );
  }

  public void iniciaClientesGrpc() {
    clientCamiones = new GrpcClientCamionImplementation();
    clientAuth = new GrpcClientAuthImplementation();
    clientLogistica = new GrpcClientLogisticaImplementation();
    clientNecesidad = new GrpcClientNecesidadImplementation();
    clientPlanificacion = new GrpcClientPlaniImplementation();
    gestionDonaciones = new GrpcClientGestionDonacionesImplementation();
    clientRuta = new GrpcClientRutaImplementation();
    clientUsuario = new GrpcClientUsuarioImplementation();
    iniciarMonitoreo();
    System.out.println("Inicializados clientes grpc");
  }

  public void iniciarMonitoreo() {
    clientMonitoreo.suscripcionUbicaciones(clientMonitoreo::procesarUbicacion);
    System.out.println("Iniciado servicio de Monitoreo");
  }

  public void finalizarClientes() {
    clientCamiones.cerrarCanal();
    clientAuth.cerrarCanal();
    clientLogistica.cerrarCanal();
    clientNecesidad.cerrarCanal();
    clientPlanificacion.cerrarCanal();
    gestionDonaciones.cerrarCanal();
    clientRuta.cerrarCanal();
    clientMonitoreo.cerrarCanal();
    clientUsuario.cerrarCanal();
    System.out.println("Clientes grpc cerrados.");
  }

  public static GrpcClientCamionImplementation getClientCamiones() {
    return clientCamiones;
  }

  public static GrpcClientGestionDonacionesImplementation getGestionDonaciones() {
    return gestionDonaciones;
  }

  public static GrpcClientAuthImplementation getClientAuth() {
    return clientAuth;
  }

  public static GrpcClientLogisticaImplementation getClientLogistica() {
    return clientLogistica;
  }

  public static GrpcClientNecesidadImplementation getClientNecesidad() {
    return clientNecesidad;
  }

  public static GrpcClientPlaniImplementation getClientPlanificacion() {
    return clientPlanificacion;
  }

  public static GrpcClientRutaImplementation getClientRuta() {
    return clientRuta;
  }

  public static GrpcClientMonitoreoImplementation getClientMonitoreo() {
    return clientMonitoreo;
  }

  public static GrpcClientUsuarioImplementation getClientUsuario() {
    return clientUsuario;
  }

}