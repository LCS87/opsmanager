package com.opsmanager.organizations.application.port.in;

import com.opsmanager.organizations.application.command.UpdateMemberCommand;
import com.opsmanager.organizations.application.query.MemberFilter;
import com.opsmanager.organizations.application.query.MemberView;
import com.opsmanager.shared.application.PagedResult;
import com.opsmanager.shared.application.security.Actor;
import java.util.UUID;

/** Casos de uso de membros da organização. */
public interface MemberUseCase {

    PagedResult<MemberView> list(Actor actor, MemberFilter filter, int page, int size);

    MemberView update(Actor actor, UUID membershipId, UpdateMemberCommand command);
}
