package ar.edu.utn.frba.dds.server;

public class App_cliente_liviano {

  public static void main(String[] args) {
    ConfiguracionCloudinary.aplicar();
    new Server().start();
  }
}
