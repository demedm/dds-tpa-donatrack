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
  public synchronized void enviar(UbicacionCamionEvento ubicacion) {
    try {
      streamObserver.onNext(ubicacion);
    } catch (Exception e) {
      streamObserver.onError(e);
    }
  }

  public Set<String> getPatentes() {
    return patentes;
  }

}
