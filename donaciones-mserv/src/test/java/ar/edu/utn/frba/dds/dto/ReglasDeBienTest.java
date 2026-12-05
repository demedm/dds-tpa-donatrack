package ar.edu.utn.frba.dds.dto;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import ar.edu.utn.frba.dds.dto.entrada.BienDTO;
import ar.edu.utn.frba.dds.dto.entrada.ReglasDeBien;
import ar.edu.utn.frba.dds.model.Bienes.Categoria;
import ar.edu.utn.frba.dds.model.Bienes.EstadoUso;
import ar.edu.utn.frba.dds.model.Bienes.Subcategoria;
import ar.edu.utn.frba.dds.model.Bienes.UnidadMedida;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;

class ReglasDeBienTest {

  private static final LocalDate HOY = LocalDate.of(2026, 12, 5);

  private final List<Subcategoria> alimentos = List.of(
      new Subcategoria(Categoria.ALIMENTOS_PERECEDEROS, "CARNES", UnidadMedida.KILOGRAMOS));
  private final List<Subcategoria> vestimenta = List.of(
      new Subcategoria(Categoria.VESTIMENTA, "PANTALONES", UnidadMedida.UNIDADES));

  private BienDTO carne() {
    BienDTO b = new BienDTO();
    b.setCategoria(Categoria.ALIMENTOS_PERECEDEROS);
    b.setSubcategoria("CARNES");
    b.setUnidad(UnidadMedida.KILOGRAMOS);
    b.setCantidad(new BigDecimal("12.5"));
    b.setFechaVencimiento(HOY.plusDays(3));
    b.setDescripcion("Cortes de res");
    return b;
  }

  private BienDTO pantalon() {
    BienDTO b = new BienDTO();
    b.setCategoria(Categoria.VESTIMENTA);
    b.setSubcategoria("PANTALONES");
    b.setUnidad(UnidadMedida.UNIDADES);
    b.setCantidad(new BigDecimal("3"));
    b.setEstadoUso(EstadoUso.NUEVO);
    b.setDescripcion("Jean talle M");
    return b;
  }

  private String mensaje(BienDTO bien, List<Subcategoria> catalogo) {
    return assertThrows(IllegalArgumentException.class,
        () -> ReglasDeBien.validarBien(1, bien, catalogo, HOY)).getMessage();
  }

  @Test
  void unBienCorrectoNoDaError() {
    assertDoesNotThrow(() -> ReglasDeBien.validarBien(1, carne(), alimentos, HOY));
    assertDoesNotThrow(() -> ReglasDeBien.validarBien(1, pantalon(), vestimenta, HOY));
  }

  @Test
  void laSubcategoriaTieneQueSerDelCatalogo() {
    BienDTO bien = carne();
    bien.setSubcategoria("CARNE MOLIDA");
    assertTrue(mensaje(bien, alimentos).contains("no existe"));
  }

  @Test
  void laUnidadYElNombreSalenDelCatalogoAunqueLleguenDistintos() {
    BienDTO bien = carne();
    bien.setSubcategoria("carnes");
    bien.setUnidad(UnidadMedida.LITROS);
    ReglasDeBien.validarBien(1, bien, alimentos, HOY);
    assertEquals("CARNES", bien.getSubcategoria());
    assertEquals(UnidadMedida.KILOGRAMOS, bien.getUnidad());
  }

  @Test
  void laCantidadTieneQueSerMayorACero() {
    BienDTO bien = carne();
    bien.setCantidad(BigDecimal.ZERO);
    assertTrue(mensaje(bien, alimentos).contains("mayor a 0"));
    bien.setCantidad(new BigDecimal("-2"));
    assertTrue(mensaje(bien, alimentos).contains("mayor a 0"));
  }

  @Test
  void laCantidadTieneUnTope() {
    BienDTO bien = carne();
    bien.setCantidad(new BigDecimal("100001"));
    assertTrue(mensaje(bien, alimentos).contains("100.000"));
  }

  @Test
  void laCantidadAdmiteComoMuchoDosDecimales() {
    BienDTO bien = carne();
    bien.setCantidad(new BigDecimal("1.234"));
    assertTrue(mensaje(bien, alimentos).contains("2 decimales"));
    bien.setCantidad(new BigDecimal("1.50"));
    assertDoesNotThrow(() -> ReglasDeBien.validarBien(1, bien, alimentos, HOY));
  }

  @Test
  void lasUnidadesSeCuentanEnEnteros() {
    BienDTO bien = pantalon();
    bien.setCantidad(new BigDecimal("2.5"));
    assertTrue(mensaje(bien, vestimenta).contains("enteros"));
  }

  @Test
  void unPerecederoNecesitaVencimiento() {
    BienDTO bien = carne();
    bien.setFechaVencimiento(null);
    assertTrue(mensaje(bien, alimentos).contains("fecha de vencimiento"));
  }

  @Test
  void noSeRegistraUnBienYaVencido() {
    BienDTO bien = carne();
    bien.setFechaVencimiento(HOY.minusDays(1));
    assertTrue(mensaje(bien, alimentos).contains("ya pasó"));
  }

  @Test
  void unBienQueVenceHoyTodaviaSeAcepta() {
    BienDTO bien = carne();
    bien.setFechaVencimiento(HOY);
    assertDoesNotThrow(() -> ReglasDeBien.validarBien(1, bien, alimentos, HOY));
  }

  @Test
  void unAlimentoNoLlevaEstadoDeUso() {
    BienDTO bien = carne();
    bien.setEstadoUso(EstadoUso.USADO);
    assertTrue(mensaje(bien, alimentos).contains("no lleva estado de uso"));
  }

  @Test
  void laRopaNecesitaEstadoDeUso() {
    BienDTO bien = pantalon();
    bien.setEstadoUso(null);
    assertTrue(mensaje(bien, vestimenta).contains("nuevo o usado"));
  }

  @Test
  void laRopaNoLlevaVencimiento() {
    BienDTO bien = pantalon();
    bien.setFechaVencimiento(HOY.plusDays(10));
    assertTrue(mensaje(bien, vestimenta).contains("no lleva fecha de vencimiento"));
  }

  @Test
  void laDescripcionEsObligatoriaYTieneLargoMaximo() {
    BienDTO bien = carne();
    bien.setDescripcion("   ");
    assertTrue(mensaje(bien, alimentos).contains("descripción"));
    bien.setDescripcion("x".repeat(201));
    assertTrue(mensaje(bien, alimentos).contains("200"));
  }

  @Test
  void elMensajeIndicaQueArticuloTieneElProblema() {
    BienDTO bien = carne();
    bien.setCantidad(BigDecimal.ZERO);
    String error = assertThrows(IllegalArgumentException.class,
        () -> ReglasDeBien.validarBien(3, bien, alimentos, HOY)).getMessage();
    assertTrue(error.startsWith("Artículo 3:"));
  }

  @Test
  void unaDonacionNecesitaArticulosPeroNoDemasiados() {
    assertThrows(IllegalArgumentException.class, () -> ReglasDeBien.validarDonacion(null, 0));
    assertThrows(IllegalArgumentException.class,
        () -> ReglasDeBien.validarDonacion(null, ReglasDeBien.MAX_ARTICULOS + 1));
    assertDoesNotThrow(() -> ReglasDeBien.validarDonacion("Caja del martes", 2));
  }

  @Test
  void laDescripcionGeneralTieneLargoMaximo() {
    assertThrows(IllegalArgumentException.class,
        () -> ReglasDeBien.validarDonacion("x".repeat(201), 1));
  }
}
