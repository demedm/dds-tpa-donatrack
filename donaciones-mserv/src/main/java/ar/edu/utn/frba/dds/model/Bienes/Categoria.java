package ar.edu.utn.frba.dds.model.Bienes;

public enum Categoria {
  MOBILIARIO("Mobiliario", false, true),
  VESTIMENTA("Vestimenta", false, true),
  ELECTRODOMESTICOS("Electrodomésticos", false, true),
  ALIMENTOS_PERECEDEROS("Alimentos Perecederos", true, false),
  ALIMENTOS_NO_PERECEDEROS("Alimentos No Perecederos", false, false),
  ALIMENTOS("Alimentos", false, false); // guardo oero solo lo usa el test

  private final String nombre;
  private final boolean perecedero;
  private final boolean usaEstado;

  Categoria(String nombre, boolean perecedero, boolean usaEstado) {
    this.nombre = nombre;
    this.perecedero = perecedero;
    this.usaEstado = usaEstado;
  }

  public String getNombre() { return nombre; }
  public boolean esPerecedero() { return perecedero; }
  public boolean usaEstado() { return usaEstado; }
}