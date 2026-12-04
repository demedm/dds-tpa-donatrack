package ar.edu.utn.frba.dds.grpcServiceImplementation;

import ar.edu.utn.frba.dds.repositories.monitoreo.MonitoreoRepositorio;
import com.monitoreoServiceGrpc.grpc.MonitoreoServiceGrpc;
import com.monitoreoServiceGrpc.grpc.SuscripcionUbicacionesRequest;
import com.monitoreoServiceGrpc.grpc.UbicacionCamionEvento;
import io.grpc.stub.StreamObserver;

import java.util.List;

public class GrpcServiceMonitoreoImplementation extends
    MonitoreoServiceGrpc.MonitoreoServiceImplBase {

  @Override
  public void suscripcionUbicaciones(SuscripcionUbicacionesRequest request,
                                   StreamObserver<UbicacionCamionEvento> responseObserver) {
    MonitoreoRepositorio.Instance.suscribir(request.getPatentesList(), responseObserver);

    List<UbicacionCamionEvento> ubicaciones =
        MonitoreoRepositorio.Instance.obtenerUltimasUbicaciones(request.getPatentesList());

    for (UbicacionCamionEvento ubicacion : ubicaciones) {
      responseObserver.onNext(ubicacion);
    }
  }
}
