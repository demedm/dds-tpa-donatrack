package ar.edu.utn.frba.dds.dto.entrada;

import ar.edu.utn.frba.dds.model.Bienes.Categoria;
import ar.edu.utn.frba.dds.model.Bienes.Subcategoria;
import ar.edu.utn.frba.dds.model.Bienes.UnidadMedida;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

// Reglas que tiene que cumplir lo que se carga al registrar una donación. Se validan acá, en el
// servidor, porque la pantalla se puede saltear: el formulario solo ayuda a cargar bien los datos.
public final class ReglasDeBien {

  public static final int MAX_ARTICULOS = 30;
  public static final int MAX_DESCRIPCION = 200;
  public static final BigDecimal MAX_CANTIDAD = new BigDecimal("100000");

  private ReglasDeBien() {
  }

  public static void validarDonacion(String descripcionGeneral, int cantidadDeArticulos) {
    if (cantidadDeArticulos < 1) {
      throw new IllegalArgumentException("Cargá al menos un artículo.");
    }
    if (cantidadDeArticulos > MAX_ARTICULOS) {
      throw new IllegalArgumentException(
          "Una donación puede tener hasta " + MAX_ARTICULOS + " artículos.");
    }
    if (descripcionGeneral != null && descripcionGeneral.trim().length() > MAX_DESCRIPCION) {
      throw new IllegalArgumentException(
          "La descripción general admite hasta " + MAX_DESCRIPCION + " caracteres.");
    }
  }

  // "catalogo" son las subcategorías que existen para la categoría del bien.
  // Además de validar, deja el bien con el nombre y la unidad que figuran en el catálogo.
  public static void validarBien(int numero, BienDTO bien, List<Subcategoria> catalogo, LocalDate hoy) {
    String prefijo = "Artículo " + numero + ": ";
    Categoria categoria = bien.getCategoria();

    // subcategoría: tiene que ser una del catálogo (evita errores de tipeo y subcategorías nuevas)
    String pedida = bien.getSubcategoria() == null ? "" : bien.getSubcategoria().trim();
    Subcategoria elegida = catalogo.stream()
        .filter(s -> s.getDescripcion().equalsIgnoreCase(pedida))
        .findFirst()
        .orElseThrow(() -> new IllegalArgumentException(prefijo + "la subcategoría \"" + pedida
            + "\" no existe en " + categoria.getNombre() + ". Elegí una de la lista."));
    bien.setSubcategoria(elegida.getDescripcion());
    bien.setUnidad(elegida.getUnidad());

    // cantidad
    BigDecimal cantidad = bien.getCantidad();
    if (cantidad == null || cantidad.signum() <= 0) {
      throw new IllegalArgumentException(prefijo + "la cantidad tiene que ser mayor a 0.");
    }
    if (cantidad.compareTo(MAX_CANTIDAD) > 0) {
      throw new IllegalArgumentException(prefijo + "la cantidad no puede superar 100.000.");
    }
    int decimales = cantidad.stripTrailingZeros().scale();
    if (decimales > 2) {
      throw new IllegalArgumentException(prefijo + "la cantidad admite hasta 2 decimales.");
    }
    if (bien.getUnidad() == UnidadMedida.UNIDADES && decimales > 0) {
      throw new IllegalArgumentException(prefijo + "las unidades se cuentan en números enteros.");
    }

    // vencimiento o estado de uso, según la categoría
    if (categoria.usaEstado()) {
      if (bien.getEstadoUso() == null) {
        throw new IllegalArgumentException(prefijo + "indicá si el bien está nuevo o usado.");
      }
      if (bien.getFechaVencimiento() != null) {
        throw new IllegalArgumentException(
            prefijo + categoria.getNombre() + " no lleva fecha de vencimiento.");
      }
    } else {
      if (bien.getFechaVencimiento() == null) {
        throw new IllegalArgumentException(prefijo + "falta la fecha de vencimiento.");
      }
      if (bien.getEstadoUso() != null) {
        throw new IllegalArgumentException(
            prefijo + categoria.getNombre() + " no lleva estado de uso.");
      }
      if (bien.getFechaVencimiento().isBefore(hoy)) {
        throw new IllegalArgumentException(
            prefijo + "la fecha de vencimiento ya pasó: no se puede registrar un bien vencido.");
      }
    }

    // descripción
    String descripcion = bien.getDescripcion() == null ? "" : bien.getDescripcion().trim();
    if (descripcion.isEmpty()) {
      throw new IllegalArgumentException(prefijo + "falta la descripción.");
    }
    if (descripcion.length() > MAX_DESCRIPCION) {
      throw new IllegalArgumentException(
          prefijo + "la descripción admite hasta " + MAX_DESCRIPCION + " caracteres.");
    }
    bien.setDescripcion(descripcion);
  }
}
