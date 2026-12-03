package com.suizo.ps4.viewnode.util;

import io.grpc.Status;
import io.grpc.StatusRuntimeException;

public class GrpcErrorUtil {

    public static String toUserMessage(StatusRuntimeException e, String serviceName) {
        Status.Code code = e.getStatus().getCode();
        return switch (code) {
            case UNAVAILABLE -> serviceName + " is currently unreachable. Please try again shortly.";
            case DEADLINE_EXCEEDED -> serviceName + " timed out. The server may be overloaded or offline.";
            default -> {
                String desc = e.getStatus().getDescription();
                yield (desc != null && !desc.isBlank()) ? desc : (serviceName + " error (" + code + ")");
            }
        };
    }

    public static boolean isTransientFailure(StatusRuntimeException e) {
        Status.Code code = e.getStatus().getCode();
        return code == Status.Code.UNAVAILABLE
                || code == Status.Code.DEADLINE_EXCEEDED
                || code == Status.Code.RESOURCE_EXHAUSTED;
    }
}