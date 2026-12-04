package ar.edu.utn.frba.dds.main;

import ar.edu.utn.frba.dds.exceptions.UsuarioNotFoundException;
import ar.edu.utn.frba.dds.model.Bienes.Bien;
import ar.edu.utn.frba.dds.model.Bienes.Categoria;
import ar.edu.utn.frba.dds.model.Bienes.PorVencimiento;
import ar.edu.utn.frba.dds.model.Bienes.Subcategoria;
import ar.edu.utn.frba.dds.model.Bienes.UnidadMedida;
import ar.edu.utn.frba.dds.model.Donaciones.Donacion;
import ar.edu.utn.frba.dds.model.donantes.Identificacion;
import ar.edu.utn.frba.dds.model.donantes.MedioPreferido;
import ar.edu.utn.frba.dds.model.donantes.Persona;
import ar.edu.utn.frba.dds.model.donantes.PersonaFisica;
import ar.edu.utn.frba.dds.model.donantes.PersonaJuridica;
import ar.edu.utn.frba.dds.model.donantes.TipoDocumento;
import ar.edu.utn.frba.dds.model.entidad.EntidadBeneficiaria;
import ar.edu.utn.frba.dds.model.medioscontacto.Mail;
import ar.edu.utn.frba.dds.model.necesidad.Necesidad;
import ar.edu.utn.frba.dds.model.necesidad.Peticion;
import ar.edu.utn.frba.dds.model.usuarios.Rol;
import ar.edu.utn.frba.dds.model.usuarios.Usuario;
import ar.edu.utn.frba.dds.repositories.EntidadRepository;
import ar.edu.utn.frba.dds.repositories.DonacionesRepository;
import ar.edu.utn.frba.dds.repositories.DonanteRepository;
import ar.edu.utn.frba.dds.repositories.usuarios.UsuariosRepositorio;
import io.github.flbulgarelli.jpa.extras.simple.WithSimplePersistenceUnit;
import org.mindrot.jbcrypt.BCrypt;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.*;

public class Bootstrap {
	private static Long comedorId;

	private record ItemCatalogo(Categoria categoria,String nombre, UnidadMedida unidad){};

	private static Map<String, Subcategoria> cargarCatalogo(WithSimplePersistenceUnit p) {
		List<ItemCatalogo> items = List.of(
				new ItemCatalogo(Categoria.ALIMENTOS_PERECEDEROS, "CARNES", UnidadMedida.KILOGRAMOS),
				new ItemCatalogo(Categoria.ALIMENTOS_PERECEDEROS, "YOGURES", UnidadMedida.KILOGRAMOS),
				new ItemCatalogo(Categoria.ALIMENTOS_PERECEDEROS, "FRUTAS", UnidadMedida.KILOGRAMOS),
				new ItemCatalogo(Categoria.ALIMENTOS_PERECEDEROS, "QUESOS", UnidadMedida.KILOGRAMOS),
				new ItemCatalogo(Categoria.ALIMENTOS_PERECEDEROS, "VERDURAS", UnidadMedida.KILOGRAMOS),
				new ItemCatalogo(Categoria.ALIMENTOS_NO_PERECEDEROS, "FIDEOS SECOS", UnidadMedida.KILOGRAMOS),
				new ItemCatalogo(Categoria.ALIMENTOS_NO_PERECEDEROS, "ARROZ", UnidadMedida.KILOGRAMOS),
				new ItemCatalogo(Categoria.ALIMENTOS_NO_PERECEDEROS, "ACEITE VEGETAL", UnidadMedida.LITROS),
				new ItemCatalogo(Categoria.ALIMENTOS_NO_PERECEDEROS, "LEGUMBRES SECAS", UnidadMedida.KILOGRAMOS),
				new ItemCatalogo(Categoria.VESTIMENTA, "CAMPERAS DE ABRIGO", UnidadMedida.UNIDADES),
				new ItemCatalogo(Categoria.VESTIMENTA, "PANTALONES", UnidadMedida.UNIDADES),
				new ItemCatalogo(Categoria.VESTIMENTA, "ROPA INFANTIL", UnidadMedida.UNIDADES),
				new ItemCatalogo(Categoria.MOBILIARIO, "SILLAS", UnidadMedida.UNIDADES),
				new ItemCatalogo(Categoria.MOBILIARIO, "MESAS", UnidadMedida.UNIDADES),
				new ItemCatalogo(Categoria.MOBILIARIO, "SILLONES", UnidadMedida.UNIDADES),
				new ItemCatalogo(Categoria.MOBILIARIO, "CAMAS", UnidadMedida.UNIDADES),
				new ItemCatalogo(Categoria.ELECTRODOMESTICOS, "HELADERAS", UnidadMedida.UNIDADES),
				new ItemCatalogo(Categoria.ELECTRODOMESTICOS, "LICUADORAS", UnidadMedida.UNIDADES),
				new ItemCatalogo(Categoria.ELECTRODOMESTICOS, "CONGELADORAS", UnidadMedida.UNIDADES),
				new ItemCatalogo(Categoria.ELECTRODOMESTICOS, "TELEVISORES", UnidadMedida.UNIDADES)
		);
		Map<String, Subcategoria> porNombre = new HashMap<>();
		for (ItemCatalogo i : items) {
			Subcategoria s = new Subcategoria(i.categoria(), i.nombre(), i.unidad());
			p.entityManager().persist(s);
			porNombre.put(i.nombre(), s);
		}
		return porNombre;
	}

	public static void init() {

		if (yaInicializado()) {
			System.out.println("Bootstrap ya creado, entonces pasaa");
			asegurarUsuariosDePrueba();
			return;
		}
		WithSimplePersistenceUnit persistence = new WithSimplePersistenceUnit() {};
		persistence.withTransaction(Bootstrap::crearNecesidadesConNecesidades);
		Map<String,Subcategoria> catalogo = cargarCatalogo(persistence);

		// La donación necesita un donante ya guardado: lo registro y lo vuelvo a leer de la base
		persistence.withTransaction( () ->
			donadores().forEach(DonanteRepository.Instance::registrarDonante));

		Persona maria = DonanteRepository.Instance.buscarPorEmail("mariaa@gmail.com").orElseThrow();
		donaciones(maria,catalogo);

		List<Usuario> listaUsuarios = usuarios();
		registrarSinCortar("donante de prueba",
			() -> UsuariosRepositorio.Instance.registrarUsuarioDeDonante(listaUsuarios.get(1), maria));
		registrarSinCortar("administrador de prueba",
			() -> UsuariosRepositorio.Instance.registrarUsuarioDeAdmin(listaUsuarios.get(0)));

		UsuariosRepositorio.Instance.withTransaction(() -> {
			Usuario userComedor = listaUsuarios.get(2);
			userComedor.setDominioId(comedorId);
			UsuariosRepositorio.Instance.entityManager().persist(userComedor);
		});
	}

	private static List<Usuario> usuarios(){
		Usuario usuario1 = new Usuario(Rol.ADMIN,
				"neme@email.com", BCrypt.hashpw("nemesito",BCrypt.gensalt()));
		Usuario usuario2 = new Usuario(Rol.DONANTE,
				"mariaa@gmail.com", BCrypt.hashpw("gatos123",BCrypt.gensalt()));
		Usuario usuario3 = new Usuario(Rol.BENEFICIARIO,
				"comedor@email.com", BCrypt.hashpw("comedor123",BCrypt.gensalt()));

		return List.of(usuario1, usuario2,usuario3);
	}

	private static List<Donacion> donaciones(Persona donante, Map<String, Subcategoria> catalogo) {
		WithSimplePersistenceUnit persistencia = new WithSimplePersistenceUnit() {};
		Subcategoria subcatArroz = catalogo.get("ARROZ");
		Subcategoria subcatFideos = catalogo.get("FIDEOS SECOS");

		Donacion donacion = persistencia.withTransaction(() -> {
			persistencia.entityManager().persist(subcatArroz);
			persistencia.entityManager().persist(subcatFideos);

			// Bienes: la cantidad está en cada bien y la segmentada la suma
			LocalDate vencimiento = LocalDate.now().plusMonths(6);
			Bien arrozBien = new Bien(subcatArroz, "foto.jpg", "Arroz Paquete 1kg", new BigDecimal("10"), new PorVencimiento(vencimiento));
			Bien fideosBien = new Bien(subcatFideos, "foto.jpg", "Fideos Matarazzo 500g", new BigDecimal("5"), new PorVencimiento(vencimiento));

			// Las segmentadas las arma la donación al crearse (una de arroz y una de fideos)
			List<Bien> bienes = new ArrayList<>(List.of(arrozBien, fideosBien));
			Donacion nueva = new Donacion("Donación de alimentos varios", bienes, donante);

			DonacionesRepository.Instance.guardar(nueva);
			return nueva;
		});

		System.out.println("Donaciones y Segmentadas inicializadas correctamente.");

		return List.of(donacion);
	}

	private static List<Persona> donadores() {
		PersonaFisica maria = new PersonaFisica();
		maria.setNombreIdentificador("Maria A");
		maria.setMail(new Mail("mariaa@gmail.com"));
		maria.setMedioPreferido(MedioPreferido.MAIL);
		maria.setEdad(46);
		maria.setIdentificacion(new Identificacion(TipoDocumento.DNI, "30111222"));
		PersonaJuridica org = new PersonaJuridica();
		org.setNombreIdentificador("Patitas");
		org.setMail(new Mail("patitas@org.com"));
		org.setMedioPreferido(MedioPreferido.MAIL);
		org.setRubro("alimenticio");
		org.setIdentificacion(new Identificacion(TipoDocumento.CUIT, "30712345671"));
		return Arrays.asList(maria, org);
	}

	private static void crearNecesidadesConNecesidades() {

		// EntidadBeneficiaria comedor = new EntidadBeneficiaria(
		//		"Av. Medrano 951", new ArrayList<>(), "Comedor Los Pibes", null, "COMEDOR");
		EntidadBeneficiaria comedor = new EntidadBeneficiaria(
				"Av. Medrano 951", new ArrayList<>(), "Comedor Los Pibes", null,"Comedor");

		Necesidad nec1 = new Necesidad();
		nec1.setDescripcion("Comida para invierno");
		nec1.setTipo(Necesidad.TipoNecesidad.NORMAL);

		Peticion pet1 = new Peticion("ARROZ", new BigDecimal("100"));
		Peticion pet2 = new Peticion("FIDEOS", new BigDecimal("50"));
		nec1.agregarPeticion(pet1);
		nec1.agregarPeticion(pet2);
		comedor.agregarNecesidad(nec1);
		EntidadRepository.Instance.registrar(comedor);
		comedorId = comedor.getId();

		EntidadBeneficiaria hogar = new EntidadBeneficiaria(
				"Mozart 2300", new ArrayList<>(), "Hogar San José", null,"Hogar");

		Necesidad nec2 = new Necesidad();
		nec2.setDescripcion("Medicinas semanales");
		nec2.setTipo(Necesidad.TipoNecesidad.RECURRENTE);
		nec2.setDiasRecurrencia(7);
		nec2.setProximoVencimiento(LocalDate.now().minusDays(7));
		Peticion pet3 = new Peticion("IBUPROFENO", new BigDecimal("30"));
		nec2.agregarPeticion(pet3);
		hogar.agregarNecesidad(nec2);
		EntidadRepository.Instance.registrar(hogar);

    }
	private static boolean yaInicializado() {
		return existeUsuario("comedor@email.com");
	}

	private static boolean existeUsuario(String email) {
		try {
			UsuariosRepositorio.Instance.buscarXmail(email);
			return true;
		} catch (UsuarioNotFoundException e) {
			return false;
		}
	}

	// Si la base ya estaba cargada, igual me aseguro de que existan el admin y el donante de prueba
	private static void asegurarUsuariosDePrueba() {
		List<Usuario> listaUsuarios = usuarios();
		Usuario admin = listaUsuarios.get(0);
		Usuario usuarioDonante = listaUsuarios.get(1);

		if (!existeUsuario(admin.getEmail())) {
			registrarSinCortar("administrador de prueba",
				() -> UsuariosRepositorio.Instance.registrarUsuarioDeAdmin(admin));
		}
		if (!existeUsuario(usuarioDonante.getEmail())) {
			DonanteRepository.Instance.buscarPorEmail("mariaa@gmail.com")
				.ifPresent(maria -> registrarSinCortar("donante de prueba",
					() -> UsuariosRepositorio.Instance.registrarUsuarioDeDonante(usuarioDonante, maria)));
		}
	}

	// El admin se registra también en logística (puerto 9091): si ese servicio no está levantado
	// falla. No quiero que eso corte el arranque ni deje la carga a medias, solo aviso.
	private static void registrarSinCortar(String descripcion, Runnable registro) {
		try {
			registro.run();
		} catch (RuntimeException e) {
			System.err.println("No se pudo crear el " + descripcion + ": " + e.getMessage()
				+ " (¿está corriendo logística en el puerto 9091? Reiniciá donaciones cuando lo esté)");
		}
	}
}