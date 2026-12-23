package com.aljawas.backend.news.service;

import com.aljawas.backend.news.dto.CreateNoticiaDto;
import com.aljawas.backend.news.dto.NoticiaResponseDto;
import com.aljawas.backend.news.model.Noticia;
import com.aljawas.backend.shared.ajustes.Ajuste;
import com.aljawas.backend.shared.ajustes.Ajustes;
import com.aljawas.backend.shared.error.ApiException;
import com.aljawas.backend.shared.paginacion.ConsultaPaginada;
import com.aljawas.backend.shared.paginacion.Pagina;
import com.aljawas.backend.shared.paginacion.PeticionPagina;
import com.aljawas.backend.adjuntos.service.AdjuntosService;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.transaction.Transactional;
import jakarta.ws.rs.core.Response;

import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/** Tablón del local: avisos y noticias, con borradores y avisos fijados arriba. */
@ApplicationScoped
public class NoticiaService {

    static final int MAX_TITULO = 255;

    @PersistenceContext
    private EntityManager em;

    @Inject
    Ajustes ajustes;

    @Inject
    AdjuntosService adjuntos;

    @Transactional
    public Noticia crear(Integer localId, Integer autorId, CreateNoticiaDto dto) {
        Noticia noticia = new Noticia(localId, null, null, autorId);
        aplicar(noticia, dto);
        noticia.setImagenes(imagenes(localId, dto.imagenes()));
        noticia.setPublicada(Boolean.TRUE.equals(dto.publicar()));
        em.persist(noticia);
        return noticia;
    }

    @Transactional
    public Noticia actualizar(Integer id, CreateNoticiaDto dto) {
        Noticia noticia = obtener(id);
        aplicar(noticia, dto);
        if (dto.imagenes() != null) {
            noticia.setImagenes(imagenes(noticia.getLocalId(), dto.imagenes()));
        }
        return noticia;
    }

    /** Publicar le pone la fecha de ahora; despublicar la devuelve a borradores. */
    @Transactional
    public Noticia publicar(Integer id, boolean publicada) {
        Noticia noticia = obtener(id);
        noticia.setPublicada(publicada);
        return noticia;
    }

    @Transactional
    public void eliminar(Integer id) {
        em.remove(obtener(id));
    }

    public Optional<Noticia> obtenerPorId(Integer id) {
        return Optional.ofNullable(em.find(Noticia.class, id));
    }

    public Noticia obtener(Integer id) {
        return obtenerPorId(id)
            .orElseThrow(() -> new ApiException(Response.Status.NOT_FOUND, "NO_ENCONTRADO", "Noticia no encontrada"));
    }

    /** Publicadas: primero las fijadas y luego de la más reciente a la más antigua. localId null = todos (god). */
    public Pagina<Noticia> paginaPublicadas(Integer localId, PeticionPagina peticion) {
        return pagina(localId, true, peticion, "n.fijada DESC, n.fechaPublicacion DESC, n.id DESC");
    }

    /** Borradores del local, los últimos tocados primero. */
    public Pagina<Noticia> paginaBorradores(Integer localId, PeticionPagina peticion) {
        return pagina(localId, false, peticion, "n.fechaActualizacion DESC, n.id DESC");
    }

    private Pagina<Noticia> pagina(Integer localId, boolean publicadas, PeticionPagina peticion, String orden) {
        String filtroLocal = localId == null ? "" : " AND n.localId = :localId";
        ConsultaPaginada<Noticia> consulta = ConsultaPaginada
            .de(em, Noticia.class, "n", "FROM Noticia n WHERE n.publicada = " + publicadas + filtroLocal)
            .ordenadaPor(orden);
        if (localId != null) {
            consulta.param("localId", localId);
        }
        return consulta.pagina(peticion);
    }

    /** Nombres de los autores en una sola consulta. */
    public Map<Integer, String> nombres(Collection<Integer> usuarioIds) {
        Map<Integer, String> nombres = new HashMap<>();
        if (usuarioIds.isEmpty()) {
            return nombres;
        }
        @SuppressWarnings("unchecked")
        List<Object[]> filas = em.createNativeQuery("SELECT id, nombre FROM usuarios WHERE id IN (:ids)")
            .setParameter("ids", usuarioIds)
            .getResultList();
        filas.forEach(f -> nombres.put(((Number) f[0]).intValue(), (String) f[1]));
        return nombres;
    }

    public List<NoticiaResponseDto> convertir(List<Noticia> noticias) {
        Map<Integer, String> autores = nombres(noticias.stream().map(Noticia::getAutorId).distinct().toList());
        return noticias.stream().map(n -> convertirADto(n, autores.get(n.getAutorId()))).toList();
    }

    public NoticiaResponseDto convertirADto(Noticia n) {
        return convertir(List.of(n)).get(0);
    }

    private NoticiaResponseDto convertirADto(Noticia n, String autorNombre) {
        NoticiaResponseDto dto = new NoticiaResponseDto(n.getId(), n.getLocalId(), n.getTitulo(), n.getSubtitulo(),
            n.getContenido(), n.getPie(), n.getAutorId(), n.getImagenUrl(), n.getPublicada(), n.getFechaPublicacion(),
            n.getFechaCreacion(), n.getFechaActualizacion());
        dto.setAutorNombre(autorNombre);
        dto.setFijada(n.getFijada());
        dto.setImagenes(List.copyOf(n.getImagenes()));
        return dto;
    }

    /** Fotos subidas al tablón de este mismo local, sin repetir y como mucho {@link Ajuste#TABLON_MAX_IMAGENES}. */
    private List<Integer> imagenes(Integer localId, List<Integer> ids) {
        if (ids == null) {
            return List.of();
        }
        List<Integer> unicas = ids.stream().filter(Objects::nonNull).distinct().toList();
        int maximo = ajustes.entero(Ajuste.TABLON_MAX_IMAGENES);
        if (unicas.size() > maximo) {
            throw new ApiException(Response.Status.BAD_REQUEST, "DEMASIADAS_IMAGENES",
                "Una noticia admite hasta " + maximo + " fotos");
        }
        unicas.forEach(id -> adjuntos.verificarImagenTablon(id, localId));
        return unicas;
    }

    private static void aplicar(Noticia noticia, CreateNoticiaDto dto) {
        String titulo = limpio(dto.titulo());
        String contenido = limpio(dto.contenido());
        if (titulo == null || contenido == null) {
            throw new ApiException(Response.Status.BAD_REQUEST, "DATOS_INVALIDOS", "Indica título y texto");
        }
        if (titulo.length() > MAX_TITULO || longitud(dto.subtitulo()) > MAX_TITULO) {
            throw new ApiException(Response.Status.BAD_REQUEST, "DATOS_INVALIDOS",
                "El título y el subtítulo admiten hasta " + MAX_TITULO + " caracteres");
        }
        noticia.setTitulo(titulo);
        noticia.setContenido(contenido);
        noticia.setSubtitulo(limpio(dto.subtitulo()));
        noticia.setPie(limpio(dto.pie()));
        noticia.setImagenUrl(limpio(dto.imagenUrl()));
        noticia.setFijada(Boolean.TRUE.equals(dto.fijada()));
    }

    private static String limpio(String texto) {
        return texto == null || texto.isBlank() ? null : texto.trim();
    }

    private static int longitud(String texto) {
        return texto == null ? 0 : texto.trim().length();
    }
}
