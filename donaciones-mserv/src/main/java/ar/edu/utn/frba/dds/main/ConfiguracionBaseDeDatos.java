package ar.edu.utn.frba.dds.main;

import io.github.flbulgarelli.jpa.extras.simple.WithSimplePersistenceUnit;

public class ConfiguracionBaseDeDatos {

  private ConfiguracionBaseDeDatos(){
  }

  public static void aplicar(){
    String usuario = System.getenv("DB_USER");
    String password = System.getenv("DB_PASSWORD");

    if(password == null){
      throw new IllegalStateException("No se configuró DB_PASSWORD (ver .env.example en la raiz del repo)");
    }

    WithSimplePersistenceUnit.configure(propiedades ->{
      String host = System.getenv().getOrDefault("DB_HOST", "localhost");
      propiedades.set("hibernate.connection.url", "jdbc:mariadb://" + host + ":3306/donaciones_db");

      if(usuario != null && !usuario.isBlank()){
        propiedades.set("hibernate.connection.username", usuario);
      }
      propiedades.set("hibernate.connection.password", password);
      // conexiones disponibles para atender pedidos en paralelo (por defecto Hibernate usa 20)
      propiedades.set("hibernate.connection.pool_size", System.getenv().getOrDefault("DB_POOL_SIZE", "50"));
    });

  }
}
