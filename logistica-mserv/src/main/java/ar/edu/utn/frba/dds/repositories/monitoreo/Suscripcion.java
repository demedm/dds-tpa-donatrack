package ar.edu.utn.frba.dds.repositories.monitoreo;

import com.monitoreoServiceGrpc.grpc.SuscripcionUbicacionesRequest;
import com.monitoreoServiceGrpc.grpc.UbicacionCamionEvento;
import io.grpc.stub.StreamObserver;

import java.util.Set;

public class Suscripcion {
  private final Set<String> patentes;
  private final StreamObserver<UbicacionCamionEvento> streamObserver;

  public Suscripcion(Set<String> patentes, StreamObserver<UbicacionCamionEvento> streamObserver) {
    this.patentes = patentes;
    this.streamObserver = streamObserver;
  }

  // syncronized previene que dos reportes concurrentes escriban al mismo tiempo sobre el
  // mismo stream (previene hilos)
  // Devuelve false si el cliente ya no está escuchando (conexión cerrada o cancelada), para que
  // quien publica pueda descartar esta suscripción en lugar de fallar en cada ubicación nueva.
  public synchronized boolean enviar(UbicacionCamionEvento ubicacion) {
    try {
      streamObserver.onNext(ubicacion);
      return true;
    } catch (Exception e) {
      try {
        streamObserver.onError(e);
      } catch (Exception cierreYaHecho) {
        // la llamada ya estaba cerrada: no hay nada más que avisarle
      }
      return false;
    }
  }

  public Set<String> getPatentes() {
    return patentes;
  }

}
