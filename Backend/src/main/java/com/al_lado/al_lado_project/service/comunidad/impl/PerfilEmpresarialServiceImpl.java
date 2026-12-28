package com.al_lado.al_lado_project.service.comunidad.impl;

import com.al_lado.al_lado_project.dto.comunidad.PerfilEmpresarialDTO;
import com.al_lado.al_lado_project.entity.comunidad.PerfilEmpresarial;
import com.al_lado.al_lado_project.entity.usuario.Administrador;
import com.al_lado.al_lado_project.entity.usuario.Empleador;
import com.al_lado.al_lado_project.exception.BusinessRuleException;
import com.al_lado.al_lado_project.exception.DuplicateResourceException;
import com.al_lado.al_lado_project.exception.ResourceNotFoundException;
import com.al_lado.al_lado_project.mappers.comunidad.PerfilEmpresarialMapper;
import com.al_lado.al_lado_project.repository.comunidad.PerfilEmpresarialRepository;
import com.al_lado.al_lado_project.repository.usuario.AdministradorRepository;
import com.al_lado.al_lado_project.repository.usuario.EmpleadorRepository;
import com.al_lado.al_lado_project.security.SecurityUtils;
import com.al_lado.al_lado_project.service.comunidad.PerfilEmpresarialService;
import com.al_lado.al_lado_project.service.usuario.SuscripcionService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class PerfilEmpresarialServiceImpl implements PerfilEmpresarialService {

    private final PerfilEmpresarialRepository repository;
    private final EmpleadorRepository empleadorRepository;
    private final AdministradorRepository administradorRepository;
    private final PerfilEmpresarialMapper mapper;
    private final SuscripcionService suscripcionService;

    @Override
    @Transactional(readOnly = true)
    public PerfilEmpresarialDTO obtenerPorEmpleador(Long empleadorId) {
        PerfilEmpresarial perfil = repository.findByEmpleadorId(empleadorId)
                .orElseThrow(() -> new ResourceNotFoundException("Este empleador no tiene perfil empresarial cargado."));
        // AL-SEC-006: el endpoint es público; el CUIT y los emails del empleador y del
        // supervisor sólo los ven el empleador titular y ADMIN.
        return SecurityUtils.canViewPrivateDataOf(empleadorId)
                ? mapper.toDTO(perfil)
                : mapper.toDTOPublic(perfil);
    }

    @Override
    @Transactional
    public PerfilEmpresarialDTO guardar(Long empleadorId, PerfilEmpresarialDTO dto) {
        SecurityUtils.requireSelfOrAdmin(empleadorId);
        if (!suscripcionService.esProVigente(empleadorId)) {
            throw new BusinessRuleException("El perfil empresarial requiere una suscripción PRO vigente.");
        }
        Empleador empleador = empleadorRepository.findById(empleadorId)
                .orElseThrow(() -> new ResourceNotFoundException("Empleador no encontrado con ID: " + empleadorId));

        if (dto.getCuit() != null && !dto.getCuit().isBlank()) {
            repository.findByCuit(dto.getCuit()).ifPresent(existente -> {
                Long propietarioId = existente.getEmpleador() != null ? existente.getEmpleador().getId() : null;
                if (propietarioId == null || !propietarioId.equals(empleadorId)) {
                    throw new DuplicateResourceException("Ese CUIT ya está registrado por otro empleador.");
                }
            });
        }

        PerfilEmpresarial perfil = repository.findByEmpleadorId(empleadorId)
                .orElseGet(() -> mapper.toEntity(dto));

        perfil.setNombreEmpresa(dto.getNombreEmpresa());
        perfil.setCuit(dto.getCuit());
        perfil.setDescripcion(dto.getDescripcion());
        perfil.setSitioWeb(dto.getSitioWeb());
        perfil.setUrlLogo(dto.getUrlLogo());
        perfil.setEmpleador(empleador);

        return mapper.toDTO(repository.save(perfil));
    }

    @Override
    @Transactional
    public PerfilEmpresarialDTO verificar(Long id, Long supervisorId) {
        if (!SecurityUtils.isAdmin() || SecurityUtils.currentUserId() == null) {
            throw new org.springframework.security.access.AccessDeniedException("Se requiere una sesión de administrador.");
        }
        Long actualId = SecurityUtils.currentUserId();
        if (supervisorId != null && !supervisorId.equals(actualId)) {
            throw new org.springframework.security.access.AccessDeniedException("El supervisor debe ser el administrador autenticado.");
        }
        PerfilEmpresarial perfil = repository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Perfil empresarial no encontrado con ID: " + id));

        if (perfil.isVerificado()) {
            return mapper.toDTO(perfil);
        }

        Administrador supervisor = administradorRepository.findById(actualId)
                .orElseThrow(() -> new ResourceNotFoundException("Administrador no encontrado con ID: " + supervisorId));

        perfil.setVerificado(true);
        perfil.setSupervisadoPor(supervisor);

        return mapper.toDTO(repository.save(perfil));
    }
}