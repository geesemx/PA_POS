package mx.com.bienestarpos.service;

import mx.com.bienestarpos.interfaces.ReturnDao;
import mx.com.bienestarpos.model.ReturnCommand;
import mx.com.bienestarpos.model.ReturnLineRequest;
import mx.com.bienestarpos.model.ReturnReceipt;
import mx.com.bienestarpos.model.ReturnedSaleLine;
import mx.com.bienestarpos.model.RefundMethod;
import mx.com.bienestarpos.model.Permission;
import mx.com.bienestarpos.util.CurrentSession;

import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;

public class ReturnService {
    private final ReturnDao returns;
    public ReturnService(ReturnDao returns) { this.returns = Objects.requireNonNull(returns); }
    public List<ReturnedSaleLine> returnableLines(long saleId) {
        AccessControlService.require(Permission.RETURNS);
        if (saleId <= 0) throw new IllegalArgumentException("Selecciona una venta válida.");
        return returns.findReturnableLines(saleId);
    }
    public List<ReturnReceipt> history(long saleId) { AccessControlService.require(Permission.RETURNS); return returns.findBySaleId(saleId); }
    public List<ReturnReceipt> recentHistory() {
        AccessControlService.require(Permission.RETURNS);
        var user = CurrentSession.requireUser();
        Long scopeUser = "CAJERO".equals(user.role()) ? user.id() : null;
        return returns.findRecent(scopeUser, 50);
    }
    public ReturnReceipt process(long saleId, String reason, List<ReturnLineRequest> lines, RefundMethod refundMethod) {
        AccessControlService.require(Permission.RETURNS);
        if (CurrentSession.user().isEmpty()) throw new IllegalArgumentException("Inicia sesión para registrar una devolución.");
        if (reason == null || reason.trim().length() < 3 || reason.trim().length() > 500) throw new IllegalArgumentException("Escribe un motivo de devolución de 3 a 500 caracteres.");
        if (lines == null || lines.isEmpty()) throw new IllegalArgumentException("Agrega al menos un producto a la devolución.");
        if (refundMethod == null) throw new IllegalArgumentException("Selecciona el método de reembolso.");
        HashSet<Long> ids = new HashSet<>();
        for (ReturnLineRequest line : lines) if (line == null || line.saleLineId() <= 0 || !ids.add(line.saleLineId())) throw new IllegalArgumentException("Hay productos repetidos o inválidos en la devolución.");
        return returns.completeReturn(new ReturnCommand(saleId, CurrentSession.requireUser().id(), reason.trim(), LocalDateTime.now(), lines, refundMethod));
    }
}
