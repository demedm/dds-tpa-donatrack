package ar.edu.utn.frba.dds.clients;

import io.javalin.http.sse.SseClient;

import java.util.Set;

public class ClienteSse {
  private final SseClient cliente;
  private final boolean todosLosCamiones;
  private final Set<String> patentes;

  public ClienteSse(SseClient cliente, boolean todosLosCamiones, Set<String> patentes) {
    this.cliente = cliente;
    this.todosLosCamiones = todosLosCamiones;
    this.patentes = Set.copyOf(patentes);
  }

  public boolean puedeVer(String patente) {
    return todosLosCamiones || patentes.contains(patente);
  }

  public SseClient getCliente() {
    return cliente;
  }
}
