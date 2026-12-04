package ar.edu.utn.frba.dds.clients;

import io.javalin.http.sse.SseClient;

import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import java.util.concurrent.atomic.AtomicLong;

/*Distribuye a todos los clientes los eventos de ubicacion*/
public class DistribuidorSse {
  private static final ConcurrentMap<Long, ClienteSse> clientes =
      new ConcurrentHashMap<>();

  private static final AtomicLong contador = new AtomicLong();

  public static void agregarCliente(SseClient cliente, boolean todosLosCamiones,
                                    Set<String> patentes) {
    long id = contador.incrementAndGet();

    ClienteSse nuevo = new ClienteSse(cliente, todosLosCamiones, patentes);

    cliente.keepAlive();
    clientes.put(id, nuevo);

    cliente.onClose(() -> {
      clientes.remove(id);
      System.out.println("Cliente SSE desconectado: " + id);
    });

    cliente.sendEvent("conexion", Map.of(
        "mensaje", "Conectado al seguimiento de camiones"
    ));

    System.out.println("Cliente SSE conectado: " + id);
  }

  public static void publicar(String patente, double latitud, double longitud, String timestamp) {
    Map<String, Object> ubicacion = Map.of("patente", patente, "latitud", latitud,
        "longitud", longitud, "timestamp", timestamp
    );

    clientes.forEach((id, registro) -> {
      SseClient cliente = registro.getCliente();

      try {
        if (cliente.terminated()) {
          clientes.remove(id);
          return;
        }

        if (registro.puedeVer(patente)) {
          cliente.sendEvent("ubicacion", ubicacion);
        }

      } catch (Exception e) {
        clientes.remove(id);
        System.err.println(
            "Error enviando ubicación al cliente SSE " + id
        );
      }
    });
  }

}
