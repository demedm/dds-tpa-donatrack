package ar.edu.utn.frba.dds.model;

public enum EstadoDonacion {
  EN_DEPOSITO("En depósito"),
  EN_TRASLADO("En traslado"),
  ENTREGADA("Entregada"),
  ASIGNACION_REALIZADA("Asignación realizada"),
  ENTREGA_FALLIDA("Entrega fallida"),
  LISTA_PARA_ENTREGAR("Lista para entregar"),
  VENCIDA("Vencida");

  private final String nombre;
  EstadoDonacion(String nombre) {
    this.nombre = nombre;
  }

  public String getNombre() {
    return this.nombre;
  }
}
