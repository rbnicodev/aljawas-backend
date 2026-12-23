package com.aljawas.backend.adjuntos.service;

import com.aljawas.backend.adjuntos.dto.AdjuntoResponse;
import com.aljawas.backend.adjuntos.model.Adjunto;
import com.aljawas.backend.shared.ajustes.Ajuste;
import com.aljawas.backend.shared.ajustes.Ajustes;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.transaction.Transactional;
import jakarta.ws.rs.core.Response;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermissions;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;
import org.jboss.logging.Logger;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.UUID;
import org.eclipse.microprofile.config.inject.ConfigProperty;

/**
 * Guarda archivos en disco ({@code aljawas.adjuntos.directorio}/local/año/mes/uuid). El tipo se deduce de los
 * primeros bytes, no de lo que diga el cliente: solo se aceptan imágenes (JPEG, PNG, WebP, HEIC) y PDF.
 */
@ApplicationScoped
public class AdjuntosService {

    private static final Logger LOG = Logger.getLogger(AdjuntosService.class);

    @PersistenceContext
    EntityManager em;

    @ConfigProperty(name = "aljawas.adjuntos.directorio")
    String directorio;

    @Inject
    Ajustes ajustes;

    @Transactional
    public AdjuntoResponse guardar(Integer localId, Integer usuarioId, Adjunto.Ambito ambito, Path temporal,
                                   String nombreOriginal) {
        long tamano;
        String tipo;
        try {
            tamano = Files.size(temporal);
            tipo = tipoReal(temporal);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        if (tamano == 0) {
            throw new AdjuntoException(Response.Status.BAD_REQUEST, "ARCHIVO_VACIO", "El archivo está vacío");
        }
        int maxBytes = ajustes.entero(Ajuste.ADJUNTOS_MAX_BYTES);
        if (tamano > maxBytes) {
            throw new AdjuntoException(Response.Status.REQUEST_ENTITY_TOO_LARGE, "ARCHIVO_GRANDE",
                "El archivo supera los " + (maxBytes / (1024 * 1024)) + " MB");
        }
        if (tipo == null) {
            throw new AdjuntoException(Response.Status.UNSUPPORTED_MEDIA_TYPE, "TIPO_NO_PERMITIDO",
                "Solo se admiten fotos (JPEG, PNG, WebP, HEIC) y PDF");
        }
        LocalDate hoy = LocalDate.now();
        String relativa = localId + "/" + hoy.getYear() + "/" + String.format("%02d", hoy.getMonthValue()) + "/"
            + UUID.randomUUID() + extension(tipo);
        Path destino = raiz().resolve(relativa);
        try {
            Files.createDirectories(destino.getParent());
            Files.copy(temporal, destino);
            legibleParaCopias(destino);
        } catch (IOException e) {
            throw new UncheckedIOException("No se pudo guardar el adjunto", e);
        }
        Adjunto a = new Adjunto();
        a.setLocalId(localId);
        a.setAmbito(ambito);
        a.setNombre(nombreLimpio(nombreOriginal, tipo));
        a.setTipoMime(tipo);
        a.setTamano((int) tamano);
        a.setRuta(relativa);
        a.setSubidoPor(usuarioId);
        em.persist(a);
        em.flush();
        return aDto(a);
    }

    public Adjunto obtener(Integer id) {
        Adjunto a = id == null ? null : em.find(Adjunto.class, id);
        if (a == null) {
            throw AdjuntoException.noEncontrado();
        }
        return a;
    }

    /**
     * Comprueba que un justificante se puede ligar a algo del local: es de tesorería, del local y, si se indica
     * {@code subidoPor}, lo subió esa persona.
     */
    public void verificarJustificante(Integer id, Integer localId, Integer subidoPor) {
        Adjunto a = em.find(Adjunto.class, id);
        if (a == null || !a.getLocalId().equals(localId) || a.ambito() != Adjunto.Ambito.TESORERIA
                || (subidoPor != null && !subidoPor.equals(a.getSubidoPor()))) {
            throw AdjuntoException.noEncontrado();
        }
    }

    /** Comprueba que una imagen se puede poner en una noticia: es del tablón, del local y es una foto (no un PDF). */
    public void verificarImagenTablon(Integer id, Integer localId) {
        Adjunto a = em.find(Adjunto.class, id);
        if (a == null || !a.getLocalId().equals(localId) || a.ambito() != Adjunto.Ambito.TABLON) {
            throw new AdjuntoException(Response.Status.BAD_REQUEST, "IMAGEN_INVALIDA", "Una de las fotos no existe");
        }
        if (!a.getTipoMime().startsWith("image/")) {
            throw new AdjuntoException(Response.Status.BAD_REQUEST, "IMAGEN_INVALIDA", "En el tablón solo se admiten fotos");
        }
    }

    /**
     * Borra los adjuntos que nadie usa (ni un movimiento ni una noticia) y tienen más de {@code antiguedad}: fotos
     * subidas que no se llegaron a guardar, o quitadas después. Devuelve las rutas de los archivos a borrar del disco,
     * que se borran una vez confirmada la transacción ({@link #borrarArchivos}).
     */
    @Transactional
    @SuppressWarnings("unchecked")
    public List<String> quitarHuerfanos(Duration antiguedad) {
        List<Object[]> filas = em.createNativeQuery("SELECT a.id, a.ruta FROM adjuntos a "
                + "WHERE a.fecha_creacion < :limite "
                + "AND NOT EXISTS (SELECT 1 FROM movimientos m WHERE m.adjunto_id = a.id) "
                + "AND NOT EXISTS (SELECT 1 FROM noticia_imagenes n WHERE n.adjunto_id = a.id)")
            .setParameter("limite", LocalDateTime.now().minus(antiguedad))
            .getResultList();
        if (filas.isEmpty()) {
            return List.of();
        }
        em.createNativeQuery("DELETE FROM adjuntos WHERE id IN (:ids)")
            .setParameter("ids", filas.stream().map(f -> ((Number) f[0]).intValue()).toList())
            .executeUpdate();
        return filas.stream().map(f -> (String) f[1]).toList();
    }

    /** Borra del disco; lo que falle se queda (y se avisa en el log), nunca rompe la limpieza. */
    public int borrarArchivos(List<String> rutas) {
        int borrados = 0;
        for (String ruta : rutas) {
            Path p = raiz().resolve(ruta).normalize();
            try {
                if (p.startsWith(raiz()) && Files.deleteIfExists(p)) {
                    borrados++;
                }
            } catch (IOException e) {
                LOG.warnf(e, "No se pudo borrar el adjunto %s", ruta);
            }
        }
        return borrados;
    }

    /**
     * El temporal de la subida llega con permisos 600; se deja en 644 para que las copias de seguridad del servidor
     * (que no corren con el usuario del backend) puedan leerlo.
     */
    private static void legibleParaCopias(Path archivo) {
        try {
            Files.setPosixFilePermissions(archivo, PosixFilePermissions.fromString("rw-r--r--"));
        } catch (UnsupportedOperationException | IOException e) {
            LOG.debugf("No se pudieron ajustar los permisos de %s", archivo);
        }
    }

    public Path archivo(Adjunto a) {
        Path p = raiz().resolve(a.getRuta()).normalize();
        if (!p.startsWith(raiz()) || !Files.isReadable(p)) {
            throw AdjuntoException.noEncontrado();
        }
        return p;
    }

    public static AdjuntoResponse aDto(Adjunto a) {
        return new AdjuntoResponse(a.getId(), a.getNombre(), a.getTipoMime(), a.getTamano());
    }

    private Path raiz() {
        return Path.of(directorio).toAbsolutePath().normalize();
    }

    static String tipoReal(Path archivo) throws IOException {
        byte[] c = new byte[16];
        int leidos;
        try (InputStream in = Files.newInputStream(archivo)) {
            leidos = in.readNBytes(c, 0, c.length);
        }
        c = Arrays.copyOf(c, leidos);
        if (empieza(c, 0, 0xFF, 0xD8, 0xFF)) {
            return "image/jpeg";
        }
        if (empieza(c, 0, 0x89, 'P', 'N', 'G')) {
            return "image/png";
        }
        if (texto(c, 0, "RIFF") && texto(c, 8, "WEBP")) {
            return "image/webp";
        }
        if (texto(c, 0, "%PDF")) {
            return "application/pdf";
        }
        if (texto(c, 4, "ftyp") && (texto(c, 8, "heic") || texto(c, 8, "heix") || texto(c, 8, "mif1")
                || texto(c, 8, "heif"))) {
            return "image/heic";
        }
        return null;
    }

    private static boolean empieza(byte[] c, int desde, int... esperado) {
        if (c.length < desde + esperado.length) {
            return false;
        }
        for (int i = 0; i < esperado.length; i++) {
            if ((c[desde + i] & 0xFF) != esperado[i]) {
                return false;
            }
        }
        return true;
    }

    private static boolean texto(byte[] c, int desde, String esperado) {
        byte[] e = esperado.getBytes(StandardCharsets.US_ASCII);
        return c.length >= desde + e.length && Arrays.equals(c, desde, desde + e.length, e, 0, e.length);
    }

    private static String extension(String tipo) {
        return switch (tipo) {
            case "image/jpeg" -> ".jpg";
            case "image/png" -> ".png";
            case "image/webp" -> ".webp";
            case "image/heic" -> ".heic";
            default -> ".pdf";
        };
    }

    private static String nombreLimpio(String original, String tipo) {
        String nombre = original == null ? "" : original.replaceAll("[\\\\/\\p{Cntrl}\"]", "").trim();
        if (nombre.isEmpty()) {
            nombre = "archivo" + extension(tipo);
        }
        return nombre.length() > 200 ? nombre.substring(nombre.length() - 200) : nombre;
    }
}
