package ar.edu.utn.frba.dds.clients.GrpcClientImplementation.GrpcClient;

import io.grpc.ManagedChannel;
import io.grpc.ManagedChannelBuilder;

import java.util.concurrent.TimeUnit;

public class DonacionClient {
  protected String host;
  protected int port;
  protected ManagedChannel channel;

  public DonacionClient() {
    this.host = System.getenv().getOrDefault("DONACIONES_GRPC_HOST", "localhost");
    this.port = Integer.parseInt(System.getenv().getOrDefault("DONACIONES_GRPC_PORT", "9090"));

    this.channel = ManagedChannelBuilder
        .forAddress(host, port)
        .usePlaintext()
        .build();
  }

  public void cerrarCanal() {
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
