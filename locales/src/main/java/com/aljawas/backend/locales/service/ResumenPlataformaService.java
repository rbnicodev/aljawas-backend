package com.aljawas.backend.locales.service;

import com.aljawas.backend.auth.service.OAuthService;
import com.aljawas.backend.locales.dto.ResumenPlataformaDto;
import com.aljawas.backend.locales.dto.ResumenPlataformaDto.UsoLocal;
import com.aljawas.backend.users.service.AdministradorLocalService;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.persistence.EntityManager;
import org.eclipse.microprofile.config.inject.ConfigProperty;

import java.lang.management.ManagementFactory;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;

/** Estado de la plataforma en totales, sin datos de ningún socio. */
@ApplicationScoped
public class ResumenPlataformaService {

    @Inject
    EntityManager em;

    @Inject
    AdministradorLocalService administradores;

    @Inject
    OAuthService oauth;

    @ConfigProperty(name = "quarkus.application.version", defaultValue = "")
    String version;

    public ResumenPlataformaDto obtener() {
        LocalDateTime arranque = LocalDateTime.ofInstant(
            Instant.ofEpochMilli(ManagementFactory.getRuntimeMXBean().getStartTime()), ZoneId.systemDefault());
        String migracion = (String) em.createNativeQuery("SELECT version FROM flyway_schema_history "
            + "WHERE success AND version IS NOT NULL ORDER BY installed_rank DESC LIMIT 1").getSingleResult();
        long tamano = ((Number) em.createNativeQuery("SELECT pg_database_size(current_database())")
            .getSingleResult()).longValue();
        return new ResumenPlataformaDto(version, arranque, migracion, tamano, oauth.proveedoresConfigurados(), locales());
    }

    @SuppressWarnings("unchecked")
    private List<UsoLocal> locales() {
        List<Object[]> filas = em.createNativeQuery("""
                SELECT l.id, l.codigo, l.nombre, l.activo,
                       (SELECT COUNT(*) FROM usuarios u WHERE u.local_id = l.id AND u.activo),
                       (SELECT COALESCE(SUM(a.tamano), 0) FROM adjuntos a WHERE a.local_id = l.id)
                FROM locales l ORDER BY l.id""").getResultList();
        return filas.stream().map(f -> {
            Integer id = ((Number) f[0]).intValue();
            return new UsoLocal(id, (String) f[1], (String) f[2], (Boolean) f[3], ((Number) f[4]).intValue(),
                administradores.estado(id), ((Number) f[5]).longValue());
        }).toList();
    }
}
