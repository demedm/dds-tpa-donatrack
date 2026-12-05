package ar.edu.utn.frba.dds.main;

import io.github.flbulgarelli.jpa.extras.simple.WithSimplePersistenceUnit;
import io.grpc.ForwardingServerCall;
import io.grpc.Metadata;
import io.grpc.ServerCall;
import io.grpc.ServerCallHandler;
import io.grpc.ServerInterceptor;
import io.grpc.Status;

// Cada hilo que atiende un pedido se queda con su EntityManager: con su conexión a la base y con
// copias de los datos que leyó. Si no se cierra, ese hilo sigue viendo datos viejos (una donación
// asignada que figura "en depósito") y, con muchos hilos, se agota el pool de conexiones.
// Este interceptor libera el EntityManager del hilo cuando termina cada llamada gRPC.
public class CierraConexionPorLlamada implements ServerInterceptor {

  @Override
  public <ReqT, RespT> ServerCall.Listener<ReqT> interceptCall(
      ServerCall<ReqT, RespT> llamada, Metadata encabezados, ServerCallHandler<ReqT, RespT> siguiente) {

    ServerCall<ReqT, RespT> conCierre = new ForwardingServerCall.SimpleForwardingServerCall<>(llamada) {
      @Override
      public void close(Status estado, Metadata cola) {
        try {
          super.close(estado, cola);
        } finally {
          WithSimplePersistenceUnit.dispose();
        }
      }
    };
    return siguiente.startCall(conCierre, encabezados);
  }
}
