package server;

import model.AppStatus;
import model.Client;
import model.PensionType;
import service.PensAppService;

import java.math.BigDecimal;
import java.util.function.Supplier;

final class RequestHandler {
    private final PensAppService service;
    private final Supplier<Client> clientLoader;

    RequestHandler(PensAppService service, Supplier<Client> clientLoader) {
        this.service = service;
        this.clientLoader = clientLoader;
    }

    Response handle(Request request) {
        if (request == null || request.action() == null || request.action().isBlank()) {
            return Response.error("BAD_REQUEST", "Укажите действие в поле action");
        }
        return switch (request.action()) {
            case "PING" -> Response.ok("PONG");
            case "FORECAST" -> forecast(request.pensionType());
            case "APPLICATIONS" -> Response.ok(service.findByApplicant(clientLoader.get())
                    .stream()
                    .map(app -> new AppSummary(app.getId(), app.getPensionType(),
                            app.getStatus(), app.getAssignedAmount().orElse(null)))
                    .toList());
            default -> Response.error("UNKNOWN_ACTION", "Действие не поддерживается");
        };
    }

    private Response forecast(PensionType type) {
        if (type == null) {
            return Response.error("BAD_REQUEST", "Укажите вид пенсии в поле pensionType");
        }
        return Response.ok(service.forecast(clientLoader.get(), type));
    }

    record Request(String action, PensionType pensionType) {
    }

    record Response(boolean ok, String code, String message, Object data) {
        static Response ok(Object data) {
            return new Response(true, "OK", null, data);
        }
        static Response error(String code, String message) {
            return new Response(false, code, message, null);
        }
    }

    record AppSummary(long id, PensionType pensionType, AppStatus status, BigDecimal assignedAmount) {
    }
}

