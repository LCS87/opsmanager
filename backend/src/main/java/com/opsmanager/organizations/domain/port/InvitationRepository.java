package com.opsmanager.organizations.domain.port;

import com.opsmanager.organizations.domain.model.Invitation;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Porta de persistência de convites. */
public interface InvitationRepository {

    Optional<Invitation> findById(UUID organizationId, UUID id);

    /** Busca global por hash do token (usada no aceite público, em sessão root). */
    Optional<Invitation> findByTokenHash(String tokenHash);

    /** Todos os convites da organização, do mais recente para o mais antigo. */
    List<Invitation> findByOrganization(UUID organizationId);

    Invitation save(Invitation invitation);
}
