package ar.edu.utn.frba.dds.clients.GrpcClientImplementation;

import ar.edu.utn.frba.dds.clients.DistribuidorSse;
import ar.edu.utn.frba.dds.clients.GrpcClientImplementation.GrpcClient.LogisticaClient;
import ar.edu.utn.frba.dds.grpc.PlanificacionServiceGrpc;
import com.monitoreoServiceGrpc.grpc.MonitoreoServiceGrpc;
import com.monitoreoServiceGrpc.grpc.SuscripcionUbicacionesRequest;
import com.monitoreoServiceGrpc.grpc.UbicacionCamionEvento;
import io.grpc.ManagedChannel;
import io.grpc.ManagedChannelBuilder;
import io.grpc.stub.ClientCallStreamObserver;
import io.grpc.stub.ClientResponseObserver;
import io.grpc.stub.StreamObserver;

import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;

public class GrpcClientMonitoreoImplementation extends LogisticaClient {

  private final MonitoreoServiceGrpc.MonitoreoServiceStub stub;
  private ClientCallStreamObserver<SuscripcionUbicacionesRequest> stream;

  public GrpcClientMonitoreoImplementation() {
    String host = System.getenv().getOrDefault("LOGISTICA_GRPC_HOST", "localhost");
    int port = Integer.parseInt(System.getenv().getOrDefault("LOGISTICA_GRPC_PORT", "9091"));

    ManagedChannel channel = ManagedChannelBuilder
        .forAddress(host, port)
        .usePlaintext()
        .build();

    this.stub = MonitoreoServiceGrpc.newStub(channel);
  }

  // para suscribirse a la ubicación de un camión específico
  public void suscripcionUbicaciones(String patente,
                                     Consumer<UbicacionCamionEvento> recibirUbicacion) {
    dejarDeSeguirUbicaciones();

    SuscripcionUbicacionesRequest request = SuscripcionUbicacionesRequest.newBuilder()
        .addPatentes(patente)
        .build();

    iniciarStream(request, recibirUbicacion);
  }

  // para suscribirse a la ubicación de todos los camiones
  public void suscripcionUbicaciones(Consumer<UbicacionCamionEvento> recibirUbicacion) {
    dejarDeSeguirUbicaciones();

    SuscripcionUbicacionesRequest request = SuscripcionUbicacionesRequest.newBuilder().build();

    iniciarStream(request, recibirUbicacion);
  }

  private void iniciarStream(SuscripcionUbicacionesRequest request,
                             Consumer<UbicacionCamionEvento> recibirUbicacion) {
    stub.suscripcionUbicaciones(
        request,
        new ClientResponseObserver<
            SuscripcionUbicacionesRequest,
            UbicacionCamionEvento
            >() {
          @Override
          public void beforeStart(
              ClientCallStreamObserver<SuscripcionUbicacionesRequest> requestStream
          ) {
            stream = requestStream;
          }

          @Override
          public void onNext(UbicacionCamionEvento ubicacion) {
            System.out.println(
                "UBICACIÓN RECIBIDA: " + ubicacion.getPatente() +
                    " | Latitud: " + ubicacion.getLatitud() +
                    " | Longitud: " + ubicacion.getLongitud()
            );
            recibirUbicacion.accept(ubicacion);
          }

          @Override
          public void onError(Throwable throwable) {
            System.err.println(
                "Error en el stream de ubicaciones: "
                    + throwable.getMessage()
            );
            stream = null;
          }

          @Override
          public void onCompleted() {
            System.out.println("El servidor finalizó el stream.");
            stream = null;
          }
        }
    );
  }

  public void procesarUbicacion(UbicacionCamionEvento ubicacion) {
    DistribuidorSse.publicar(ubicacion.getPatente(), ubicacion.getLatitud(),
        ubicacion.getLongitud(), ubicacion.getTimestamp()
    );
  }

  public void dejarDeSeguirUbicaciones() {

    if (stream != null) {
      stream.cancel("El cliente ya no necesita actualizaciones", null);
      stream = null;
    }
  }

  @Override
  public void cerrarCanal() {
    dejarDeSeguirUbicaciones();
    if (channel == null || channel.isShutdown()) {
      return;
    }

    channel.shutdown();

    try {
      if (!channel.awaitTermination(5, TimeUnit.SECONDS)) {
        channel.shutdownNow();
      }
    } catch (InterruptedException e) {
      channel.shutdownNow();
      Thread.currentThread().interrupt();
    }
  }

}
