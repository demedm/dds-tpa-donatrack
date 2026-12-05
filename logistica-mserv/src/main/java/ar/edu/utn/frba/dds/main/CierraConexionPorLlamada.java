package ar.edu.utn.frba.dds.main;

import io.github.flbulgarelli.jpa.extras.simple.WithSimplePersistenceUnit;
import io.grpc.ForwardingServerCall;
import io.grpc.Metadata;
import io.grpc.ServerCall;
import io.grpc.ServerCallHandler;
import io.grpc.ServerInterceptor;
import io.grpc.Status;

// Cada hilo que atiende un pedido se queda con su EntityManager (y su conexión a la base) para
// siempre. Con varios hilos distintos se agota el pool y todo lo que toca la base falla.
// Este interceptor libera la conexión del hilo cuando termina cada llamada gRPC.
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
