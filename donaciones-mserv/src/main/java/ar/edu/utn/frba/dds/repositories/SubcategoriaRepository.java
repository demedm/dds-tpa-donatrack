package ar.edu.utn.frba.dds.repositories;

import ar.edu.utn.frba.dds.model.Bienes.Categoria;
import ar.edu.utn.frba.dds.model.Bienes.Subcategoria;
import ar.edu.utn.frba.dds.model.Bienes.UnidadMedida;
import io.github.flbulgarelli.jpa.extras.simple.WithSimplePersistenceUnit;

import java.util.Collections;
import java.util.List;

public class SubcategoriaRepository implements WithSimplePersistenceUnit {

    public static final SubcategoriaRepository Instance = new SubcategoriaRepository();    private SubcategoriaRepository() {}

  public Subcategoria buscarOCrear (Categoria categoria, String descripcion, UnidadMedida unidad){
    return entityManager()
        .createQuery("from Subcategoria s where s.categoria = :categoria and s.descripcion = :descripcion", Subcategoria.class)
        .setParameter("categoria",categoria)
        .setParameter("descripcion",descripcion)
        .getResultStream()
        .findFirst()
        .orElseGet(() -> {
          Subcategoria nueva = new Subcategoria(categoria,descripcion,unidad);
          entityManager().persist(nueva);
          return nueva;
        });

  }

  /** Unidad de medida del catálogo para un ítem (por su nombre), o "" si no está. */
  public String unidadDe(String descripcion) {
    if (descripcion == null) return "";
    return entityManager()
        .createQuery("from Subcategoria s where s.descripcion = :descripcion", Subcategoria.class)
        .setParameter("descripcion", descripcion)
        .setMaxResults(1)
        .getResultStream()
        .findFirst()
        .map(s -> s.getUnidad().name())
        .orElse("");
  }

  public List<Subcategoria> findByCategoria(String categoria){
    try {
        Categoria categoriaEnum = Categoria.valueOf(categoria.toUpperCase());
        return entityManager()
                .createQuery("SELECT s FROM Subcategoria s WHERE s.categoria = :cat", Subcategoria.class)
                .setParameter("cat", categoriaEnum)
                .getResultList();
    } catch (IllegalArgumentException | NullPointerException e) {
        return Collections.emptyList();
    }}
}
