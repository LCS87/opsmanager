package com.opsmanager.organizations.application.port.out;

import com.opsmanager.organizations.application.query.MemberSearchCriteria;
import com.opsmanager.organizations.application.query.MemberView;
import com.opsmanager.shared.application.PagedResult;
import java.util.Optional;
import java.util.UUID;

/** Porta da consulta paginada de membros (read model com join de users e departments). */
public interface MemberQueryPort {

    PagedResult<MemberView> search(MemberSearchCriteria criteria);

    Optional<MemberView> findById(UUID organizationId, UUID membershipId);
}
