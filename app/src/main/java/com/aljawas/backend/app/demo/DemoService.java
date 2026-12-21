package com.aljawas.backend.app.demo;

import com.aljawas.backend.adjuntos.service.AdjuntosService;
import com.aljawas.backend.auth.service.AccesoDemo;
import com.aljawas.backend.auth.service.PasswordAuthService.UsuarioAutenticado;
import com.aljawas.backend.inventario.dto.CantidadRequest;
import com.aljawas.backend.inventario.dto.ProductoRequest;
import com.aljawas.backend.inventario.service.InventarioService;
import com.aljawas.backend.locales.dto.CreateLocalDto;
import com.aljawas.backend.locales.model.Local;
import com.aljawas.backend.locales.service.LocalService;
import com.aljawas.backend.mesas.model.ProgramaMesa;
import com.aljawas.backend.mesas.service.ProgramaMesaService;
import com.aljawas.backend.payments.dto.CuentaRequest;
import com.aljawas.backend.payments.dto.GastoSocioRequest;
import com.aljawas.backend.payments.dto.MovimientoRequest;
import com.aljawas.backend.payments.service.CuotasService;
import com.aljawas.backend.payments.service.TesoreriaService;
import com.aljawas.backend.shared.error.ApiException;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.persistence.EntityManager;
import jakarta.transaction.Transactional;
import jakarta.ws.rs.core.Response;
import org.eclipse.microprofile.config.inject.ConfigProperty;
import org.jboss.logging.Logger;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.YearMonth;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;

/**
 * Demo pública: cada entrada con las credenciales del README crea un local nuevo con datos de ejemplo, solo para
 * quien entra, y {@link LimpiezaDemo} lo borra entero pasado {@code aljawas.demo.minutos}. Solo actúa en la
 * instalación de demostración ({@code aljawas.demo.activa=true}, con su propia BBDD y el correo simulado); en
 * producción las credenciales de la demo son unas credenciales incorrectas más.
 */
@ApplicationScoped
public class DemoService implements AccesoDemo {

    private static final Logger LOG = Logger.getLogger(DemoService.class);

    public static final String PREFIJO_CODIGO = "DEMO-";
    public static final String EMAIL_SOCIO = "socio@demo";
    public static final String EMAIL_JUNTA = "junta@demo";
    public static final String CONTRASENA = "demo";

    @ConfigProperty(name = "aljawas.demo.activa", defaultValue = "false")
    boolean activa;

    @ConfigProperty(name = "aljawas.demo.max-locales", defaultValue = "40")
    int maxLocales;

    @Inject
    EntityManager em;

    @Inject
    LocalService locales;

    @Inject
    TesoreriaService tesoreria;

    @Inject
    CuotasService cuotas;

    @Inject
    InventarioService inventario;

    @Inject
    ProgramaMesaService programas;

    @Inject
    AdjuntosService adjuntos;

    public boolean activa() {
        return activa;
    }

    /**
     * En la instalación de demo no se puede entrar con ninguna cuenta que no sea de una demo: ni con las de ejemplo
     * de las migraciones (god, admin...) ni con otras. Se ejecuta al arrancar.
     */
    @Transactional
    public int cerrarCuentasAjenas() {
        return em.createNativeQuery("""
                UPDATE usuarios SET activo = false, contrasena_hash = NULL
                WHERE (activo OR contrasena_hash IS NOT NULL)
                  AND (local_id IS NULL OR local_id NOT IN (SELECT id FROM locales WHERE codigo LIKE :p))""")
            .setParameter("p", PREFIJO_CODIGO + "%").executeUpdate();
    }

    @Override
    public Optional<UsuarioAutenticado> entrar(String email, String password) {
        if (!activa || email == null || !CONTRASENA.equals(password)) {
            return Optional.empty();
        }
        String e = email.trim().toLowerCase(Locale.ROOT);
        if (!e.equals(EMAIL_SOCIO) && !e.equals(EMAIL_JUNTA)) {
            return Optional.empty();
        }
        return Optional.of(crear(e.equals(EMAIL_JUNTA)));
    }

    // ========== ALTA ==========

    /** Crea el local de demo con sus datos y devuelve el usuario de quien entra. */
    @Transactional
    public UsuarioAutenticado crear(boolean junta) {
        Number abiertos = (Number) em.createNativeQuery("SELECT COUNT(*) FROM locales WHERE codigo LIKE :p")
            .setParameter("p", PREFIJO_CODIGO + "%").getSingleResult();
        if (abiertos.intValue() >= maxLocales) {
            throw new ApiException(Response.Status.SERVICE_UNAVAILABLE, "DEMO_LLENA",
                "Ahora mismo hay demasiadas demos abiertas. Prueba otra vez en unos minutos");
        }

        CreateLocalDto dto = new CreateLocalDto();
        String sufijo = UUID.randomUUID().toString().substring(0, 8);
        dto.setCodigo(PREFIJO_CODIGO + sufijo);
        dto.setNombre("Peña La Demo");
        dto.setDescripcion("Local de demostración: los datos son inventados y se borran a la hora");
        dto.setCiudad("Alcoy");
        dto.setProvincia("Alicante");
        dto.setZonaHoraria("Europe/Madrid");
        dto.setIdiomaPorDefecto("es");
        dto.setMoneda("EUR");
        Local local = locales.crear(dto);
        int l = local.getId();

        int perfilJunta = id("""
            INSERT INTO perfiles (local_id, nombre, descripcion, es_sistema, activo)
            VALUES (:l, 'Junta', 'Junta directiva: todas las funciones', false, true) RETURNING id""", "l", l);
        em.createNativeQuery("""
                INSERT INTO perfiles_roles (perfil_id, rol_id)
                SELECT :p, id FROM roles WHERE local_id = :l AND nombre IN
                    ('usuario', 'tesorero', 'noticias', 'cuartelero', 'administrador')""")
            .setParameter("p", perfilJunta).setParameter("l", l).executeUpdate();

        String dominio = sufijo + ".demo.invalid";
        int visitante = socio(l, 1, junta ? "Visitante (junta)" : "Visitante (socio)", "visitante@" + dominio,
            junta ? perfilJunta : perfil(l, "Usuario Estándar"));
        int carmen = socio(l, 2, "Carmen Ruiz", "carmen@" + dominio, perfil(l, "Administrador Local"));
        int pilar = socio(l, 3, "Pilar Navarro", "pilar@" + dominio, perfil(l, "Tesorero"));
        int andres = socio(l, 4, "Andrés Molina", "andres@" + dominio, perfil(l, "Cuartelero"));
        List<Integer> otros = new ArrayList<>();
        String[][] nombres = {{"Lucía Romero", "lucia"}, {"Javier Ortega", "javier"}, {"Marta Gil", "marta"},
            {"Sergio Peña", "sergio"}, {"Elena Vidal", "elena"}, {"Pablo Serrano", "pablo"}};
        int numero = 5;
        for (String[] n : nombres) {
            otros.add(socio(l, numero++, n[0], n[1] + "@" + dominio, perfil(l, "Usuario Estándar")));
        }
        List<Integer> todos = new ArrayList<>(List.of(visitante, carmen, pilar, andres));
        todos.addAll(otros);

        LocalDate hoy = LocalDate.now();
        reservasDeDia(l, hoy, visitante, carmen, andres, otros);
        tablon(l, carmen, pilar);
        mesas(l, hoy, andres, otros);
        tesoreria(l, hoy, visitante, pilar, todos, otros);
        existencias(l, pilar, visitante, otros);

        LOG.infof("Demo %s creada (%s)", local.getCodigo(), junta ? "junta" : "socio");
        return new UsuarioAutenticado(visitante, junta ? "Visitante (junta)" : "Visitante (socio)");
    }

    private int socio(int l, int numero, String nombre, String email, int perfilId) {
        // Sin contraseña: solo se entra por la demo, nunca con estas cuentas
        return id("""
            INSERT INTO usuarios (local_id, nombre, email, perfil_id, activo, bloqueado, es_god, numero_socio,
                                  fecha_alta, fecha_creacion, requiere_cambio_contraseña)
            VALUES (:l, :nombre, :email, :perfil, true, false, false, :numero, CURRENT_DATE - 400,
                    now() - interval '400 days', false)
            RETURNING id""", "l", l, "nombre", nombre, "email", email, "perfil", perfilId, "numero", numero);
    }

    private int perfil(int l, String nombre) {
        return ((Number) em.createNativeQuery("SELECT id FROM perfiles WHERE local_id = :l AND nombre = :n")
            .setParameter("l", l).setParameter("n", nombre).getSingleResult()).intValue();
    }

    private void reservasDeDia(int l, LocalDate hoy, int visitante, int carmen, int andres, List<Integer> otros) {
        diaReservado(l, otros.get(0), hoy.minusDays(10), true, "Cumpleaños de mi hija");
        diaReservado(l, carmen, hoy.minusDays(3), true, null);
        diaReservado(l, otros.get(1), hoy.plusDays(2), true, "Comida con los primos");
        diaReservado(l, visitante, hoy.plusDays(5), true, "Cena con amigos");
        diaReservado(l, andres, hoy.plusDays(9), true, null);
        // Pendiente de aprobar: la junta la ve en «Reservas por aprobar»
        diaReservado(l, otros.get(2), hoy.plusDays(11), false, "Merienda de la cuadrilla");
        diaReservado(l, otros.get(3), hoy.plusDays(20), true, null);
        em.createNativeQuery("""
                INSERT INTO dias_comunes (local_id, fecha, titulo, creado_por)
                VALUES (:l, :f, 'Comida de hermandad', :c)""")
            .setParameter("l", l).setParameter("f", hoy.plusDays(15)).setParameter("c", carmen).executeUpdate();
    }

    private void diaReservado(int l, int usuario, LocalDate fecha, boolean aprobada, String descripcion) {
        em.createNativeQuery("""
                INSERT INTO reservas_day (usuario_id, local_id, fecha_reserva, descripcion, confirmada, cancelada,
                                          recordatorio_enviado_en)
                VALUES (:u, :l, :f, :d, :c, false, CASE WHEN :pasada THEN now() END)""")
            .setParameter("u", usuario).setParameter("l", l).setParameter("f", fecha)
            .setParameter("d", descripcion).setParameter("c", aprobada)
            .setParameter("pasada", fecha.isBefore(LocalDate.now()))
            .executeUpdate();
    }

    private void tablon(int l, int carmen, int pilar) {
        noticia(l, carmen, true, 0, "Bienvenido a la demo",
            "Esto es una peña inventada para que pruebes la app. Todo lo que ves es de mentira y es solo tuyo: "
                + "nadie más lo ve.\n\nToca lo que quieras: reserva días, apúntate a las comidas, gasta existencias, "
                + "mira la tesorería... Dentro de una hora se borra todo. Si vuelves a entrar, empiezas de cero.\n\n"
                + "No se envía ningún correo.");
        noticia(l, carmen, false, 2, "Asamblea general",
            "El primer sábado del mes que viene, a las 18:00, asamblea general en el local. Se aprueban las cuentas "
                + "del año y se elige la nueva junta. ¡No faltéis!");
        noticia(l, pilar, false, 6, "Cuotas al día",
            "Recordad que la cuota se carga el día 1 de cada mes. Podéis pagarla en la caja del local o por "
                + "transferencia. En «Mi cuenta» veis lo que debéis.");
    }

    private void noticia(int l, int autor, boolean fijada, int haceDias, String titulo, String contenido) {
        em.createNativeQuery("""
                INSERT INTO noticias (local_id, titulo, contenido, autor_id, publicada, fijada, fecha_publicacion)
                VALUES (:l, :t, :c, :a, true, :fijada, now() - make_interval(days => :d))""")
            .setParameter("l", l).setParameter("t", titulo).setParameter("c", contenido).setParameter("a", autor)
            .setParameter("fijada", fijada).setParameter("d", haceDias)
            .executeUpdate();
    }

    private void mesas(int l, LocalDate hoy, int andres, List<Integer> otros) {
        programas.crearPlantilla(l, "Viernes cena", 1, 0, LocalTime.of(21, 0));
        programas.crearPlantilla(l, "Sábado comida", 2, 1, LocalTime.of(14, 0));
        programas.crearPlantilla(l, "Sábado cena", 3, 1, LocalTime.of(21, 0));
        programas.crearPlantilla(l, "Domingo comida", 4, 2, LocalTime.of(14, 0));
        LocalDate viernes = hoy.plusDays(3).with(TemporalAdjusters.nextOrSame(java.time.DayOfWeek.FRIDAY));
        ProgramaMesa programa = programas.crearPrograma(l, "Fiestas de la Demo", viernes);

        em.createNativeQuery("""
                UPDATE menus_mesa SET precio_adulto = 18, precio_nino = 9
                WHERE turno_id IN (SELECT id FROM turnos_mesa WHERE programa_id = :p)""")
            .setParameter("p", programa.getId()).executeUpdate();
        @SuppressWarnings("unchecked")
        List<Object[]> menus = em.createNativeQuery("""
                SELECT m.id, t.id FROM menus_mesa m JOIN turnos_mesa t ON t.id = m.turno_id
                WHERE t.programa_id = :p ORDER BY t.orden""")
            .setParameter("p", programa.getId()).getResultList();
        String[][] platos = {{"entrante", "Ensalada de la casa"}, {"entrante", "Gazpacho"},
            {"principal", "Paella de verduras"}, {"principal", "Cordero asado"}, {"principal", "Lubina a la sal"},
            {"postre", "Flan casero"}, {"postre", "Fruta del tiempo"}};
        for (int i = 0; i < menus.size(); i++) {
            int menu = ((Number) menus.get(i)[0]).intValue();
            int turno = ((Number) menus.get(i)[1]).intValue();
            List<Integer> principales = new ArrayList<>();
            for (String[] p : platos) {
                int plato = id("INSERT INTO platos_mesa (menu_id, tipo, nombre, disponible) VALUES (:m, :t, :n, true) "
                    + "RETURNING id", "m", menu, "t", p[0], "n", p[1]);
                if ("principal".equals(p[0])) {
                    principales.add(plato);
                }
            }
            // Algunos socios ya apuntados a los dos primeros turnos
            if (i < 2) {
                reservaMesa(l, turno, i == 0 ? andres : otros.get(4), 3, principales);
                reservaMesa(l, turno, otros.get(i), 2, principales);
            }
        }
    }

    private void reservaMesa(int l, int turno, int usuario, int comensales, List<Integer> principales) {
        int reserva = id("""
            INSERT INTO reservas_mesa (local_id, turno_id, usuario_id, comensales, ninos, precio_total)
            VALUES (:l, :t, :u, :c, 0, :precio) RETURNING id""",
            "l", l, "t", turno, "u", usuario, "c", comensales, "precio", BigDecimal.valueOf(18L * comensales));
        for (int i = 0; i < comensales; i++) {
            em.createNativeQuery("""
                    INSERT INTO reservas_mesa_comensales (reserva_id, orden, principal_plato_id)
                    VALUES (:r, :o, :p)""")
                .setParameter("r", reserva).setParameter("o", i + 1)
                .setParameter("p", principales.get(i % principales.size())).executeUpdate();
        }
    }

    private void tesoreria(int l, LocalDate hoy, int visitante, int pilar, List<Integer> todos, List<Integer> otros) {
        int caja = tesoreria.cuentas(l).get(0).id();
        em.createNativeQuery("UPDATE cuentas_tesoreria SET saldo_inicial = 120 WHERE id = :c")
            .setParameter("c", caja).executeUpdate();
        int banco = tesoreria.crearCuenta(l, new CuentaRequest("Banco", "BANCO", new BigDecimal("850"), true, 1)).id();
        YearMonth mes = YearMonth.from(hoy);
        // Cuota de 25 € desde el mes pasado, para que haya dos meses de cuotas
        em.createNativeQuery("""
                UPDATE parametros SET valor = CASE clave WHEN 'tesoreria.cuota_mensual' THEN '25' ELSE :desde END
                WHERE local_id = :l AND clave IN ('tesoreria.cuota_mensual', 'tesoreria.cuota_desde')""")
            .setParameter("l", l).setParameter("desde", mes.minusMonths(1).toString()).executeUpdate();

        cuotas.generar(l, mes.minusMonths(1));
        cuotas.generar(l, mes);
        // El mes pasado lo pagaron todos; este mes, todos menos tres
        for (int socio : todos) {
            cobro(l, pilar, caja, socio, "Pago · " + CuotasService.concepto(mes.minusMonths(1)), hoy.minusDays(25));
        }
        for (int socio : todos) {
            if (socio != otros.get(3) && socio != otros.get(4) && socio != otros.get(5)) {
                cobro(l, pilar, caja, socio, "Pago · " + CuotasService.concepto(mes), hoy.minusDays(2));
            }
        }

        movimiento(l, pilar, "GASTO", hoy.minusDays(20), "Alquiler del local", "320", "ALQUILER", banco, null);
        movimiento(l, pilar, "GASTO", hoy.minusDays(15), "Luz", "64.30", "SUMINISTROS", banco, null);
        movimiento(l, pilar, "GASTO", hoy.minusDays(8), "Compra de bebida", "86.50", "COMIDA_BEBIDA", caja, null);
        movimiento(l, pilar, "INGRESO", hoy.minusDays(12), "Lotería de Navidad", "180", "LOTERIA", caja, null);
        movimiento(l, pilar, "CARGO", hoy.minusDays(6), "Derrama para la barbacoa", "15", "APORTACIONES", null, visitante);
        // Un gasto que adelantó un socio y espera la aprobación del tesorero
        tesoreria.registrarGastoSocio(l, otros.get(0), new GastoSocioRequest(hoy.minusDays(1), "Bolsas de hielo",
            null, new BigDecimal("7.80"), categoria("COMIDA_BEBIDA"), null));
    }

    private void cobro(int l, int autor, int caja, int socio, String concepto, LocalDate fecha) {
        tesoreria.registrar(l, autor, new MovimientoRequest("COBRO", fecha, concepto, null, new BigDecimal("25"),
            null, caja, null, socio, null));
    }

    private void movimiento(int l, int autor, String tipo, LocalDate fecha, String concepto, String importe,
                            String categoria, Integer cuenta, Integer socio) {
        tesoreria.registrar(l, autor, new MovimientoRequest(tipo, fecha, concepto, null, new BigDecimal(importe),
            categoria(categoria), cuenta, null, socio, null));
    }

    private int categoria(String codigo) {
        return ((Number) em.createNativeQuery(
                "SELECT id FROM categorias_contables WHERE local_id IS NULL AND codigo = :c")
            .setParameter("c", codigo).getSingleResult()).intValue();
    }

    private void existencias(int l, int pilar, int visitante, List<Integer> otros) {
        int cerveza = producto(l, pilar, "Cerveza", "lata", "Bebida", "1", 24, 46);
        producto(l, pilar, "Refresco", "lata", "Bebida", "1", 12, 30);
        producto(l, pilar, "Agua", "botella", "Bebida", "0.50", 12, 20);
        int patatas = producto(l, pilar, "Patatas fritas", "bolsa", "Picoteo", "1.50", 10, 6);
        producto(l, pilar, "Café", "cápsula", "Cafetería", "0.40", 20, 35);
        producto(l, pilar, "Papel de cocina", "rollo", "Limpieza", null, 4, 5);
        producto(l, pilar, "Bolsas de basura", "rollo", "Limpieza", null, 3, 1);
        inventario.consumir(l, visitante, visitante, cerveza, new CantidadRequest(2, visitante, null));
        inventario.consumir(l, otros.get(1), otros.get(1), patatas, new CantidadRequest(1, otros.get(1), null));
        inventario.consumir(l, otros.get(2), otros.get(2), cerveza, new CantidadRequest(3, otros.get(2), null));
    }

    private int producto(int l, int autor, String nombre, String unidad, String grupo, String precio, int minimo,
                         int stock) {
        return inventario.crear(l, autor, new ProductoRequest(nombre, unidad, grupo,
            precio == null ? null : new BigDecimal(precio), minimo, true, stock)).id();
    }

    private int id(String sql, Object... parametros) {
        var q = em.createNativeQuery(sql);
        for (int i = 0; i < parametros.length; i += 2) {
            q.setParameter((String) parametros[i], parametros[i + 1]);
        }
        return ((Number) q.getSingleResult()).intValue();
    }

    // ========== BAJA ==========

    /** Locales de demo creados hace más de {@code minutos}. */
    @SuppressWarnings("unchecked")
    public List<Integer> caducados(int minutos) {
        return ((List<Number>) em.createNativeQuery("""
                SELECT id FROM locales WHERE codigo LIKE :p AND creado_en < now() - make_interval(mins => :m)""")
            .setParameter("p", PREFIJO_CODIGO + "%").setParameter("m", minutos).getResultList())
            .stream().map(Number::intValue).toList();
    }

    /**
     * Borra el local de demo con todo lo suyo y devuelve las rutas de sus archivos adjuntos, para borrarlas del disco
     * después del commit. Primero lo que no se borra en cascada al borrar el local.
     */
    @Transactional
    @SuppressWarnings("unchecked")
    public List<String> borrar(int localId) {
        String codigo = (String) em.createNativeQuery("SELECT codigo FROM locales WHERE id = :l")
            .setParameter("l", localId).getSingleResult();
        if (!codigo.startsWith(PREFIJO_CODIGO)) {
            throw new IllegalArgumentException("El local " + localId + " no es de demo");
        }
        List<String> rutas = em.createNativeQuery("SELECT ruta FROM adjuntos WHERE local_id = :l")
            .setParameter("l", localId).getResultList();
        for (String tabla : List.of("reservas_day", "noticias", "reservas_mesa", "movimientos_inventario",
                "pagos_pendientes", "gastos_fijos", "movimientos")) {
            em.createNativeQuery("DELETE FROM " + tabla + " WHERE local_id = :l").setParameter("l", localId)
                .executeUpdate();
        }
        em.createNativeQuery("DELETE FROM locales WHERE id = :l").setParameter("l", localId).executeUpdate();
        return rutas;
    }

    public void borrarArchivos(List<String> rutas) {
        if (!rutas.isEmpty()) {
            adjuntos.borrarArchivos(rutas);
        }
    }
}
