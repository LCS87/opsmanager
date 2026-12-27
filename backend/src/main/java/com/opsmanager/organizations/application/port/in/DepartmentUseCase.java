package com.opsmanager.organizations.application.port.in;

import com.opsmanager.organizations.application.command.CreateDepartmentCommand;
import com.opsmanager.organizations.application.command.UpdateDepartmentCommand;
import com.opsmanager.organizations.application.query.DepartmentView;
import com.opsmanager.shared.application.security.Actor;
import java.util.List;
import java.util.UUID;

/** Casos de uso de departamentos. */
public interface DepartmentUseCase {

    List<DepartmentView> list(Actor actor, Boolean active, String q);

    DepartmentView create(Actor actor, CreateDepartmentCommand command);

    DepartmentView update(Actor actor, UUID id, UpdateDepartmentCommand command);

    void deactivate(Actor actor, UUID id);
}
