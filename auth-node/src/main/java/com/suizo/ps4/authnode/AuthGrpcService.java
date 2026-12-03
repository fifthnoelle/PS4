package com.suizo.ps4.authnode;

import com.suizo.ps4.authnode.AuthDomainService;
import com.suizo.ps4.grpc.auth.*;
import io.grpc.Status;
import io.grpc.StatusRuntimeException;
import io.grpc.stub.StreamObserver;
import net.devh.boot.grpc.server.service.GrpcService;

@GrpcService
public class AuthGrpcService extends AuthServiceGrpc.AuthServiceImplBase {

    private final AuthDomainService authDomainService;

    public AuthGrpcService(AuthDomainService authDomainService) {
        this.authDomainService = authDomainService;
    }

    @Override
    public void register(RegisterRequest request, StreamObserver<AuthResponse> responseObserver) {
        try {
            var result = authDomainService.register(
                    request.getUsername(),
                    request.getPassword(),
                    request.getRole(),
                    request.getReferenceId()
            );
            responseObserver.onNext(toAuthResponse(result));
            responseObserver.onCompleted();
        } catch (IllegalArgumentException e) {
            responseObserver.onError(Status.INVALID_ARGUMENT.withDescription(e.getMessage()).asRuntimeException());
        } catch (StatusRuntimeException e) {
            responseObserver.onError(e);
        } catch (Exception e) {
            responseObserver.onError(Status.INTERNAL.withDescription(e.getMessage()).asRuntimeException());
        }
    }



    // when AuthController calls login, it calls this
    // serviceImpl.login((com.suizo.ps4.grpc.auth.LoginRequest) request,
    // (io.grpc.stub.StreamObserver<com.suizo.ps4.grpc.auth.AuthResponse>) responseObserver);
    // which calls login here witht he stream observer

    @Override
    public void login(LoginRequest request, StreamObserver<AuthResponse> responseObserver) {

        try {


            // passes to AuthDomainService login()
            var result = authDomainService.login(
                    request.getUsername(),
                    request.getPassword()
            );

            //result contains user details



            // result is passed to onNext and onCompleted to close handler at ServerCalls
            responseObserver.onNext(toAuthResponse(result));
            responseObserver.onCompleted();


        } catch (IllegalArgumentException e) {
            responseObserver.onError(Status.INVALID_ARGUMENT.withDescription(e.getMessage()).asRuntimeException());


        } catch (StatusRuntimeException e) {
            responseObserver.onError(e);


        } catch (Exception e) {
            responseObserver.onError(Status.INTERNAL.withDescription(e.getMessage()).asRuntimeException());


        }

    }

    @Override
    public void oAuthLogin(OAuthLoginRequest request, StreamObserver<AuthResponse> responseObserver) {
        try {
            var result = authDomainService.oauthLogin(
                    request.getProvider(),
                    request.getEmail()
            );
            responseObserver.onNext(toAuthResponse(result));
            responseObserver.onCompleted();
        } catch (IllegalArgumentException e) {
            responseObserver.onError(Status.INVALID_ARGUMENT.withDescription(e.getMessage()).asRuntimeException());
        } catch (StatusRuntimeException e) {
            responseObserver.onError(e);
        } catch (Exception e) {
            responseObserver.onError(Status.INTERNAL.withDescription(e.getMessage()).asRuntimeException());
        }
    }

    @Override
    public void validateToken(ValidateTokenRequest request, StreamObserver<ValidateTokenResponse> responseObserver) {
        try {
            var result = authDomainService.validateToken(request.getToken());
            responseObserver.onNext(ValidateTokenResponse.newBuilder()
                    .setValid(result.valid())
                    .setUserId(result.userId())
                    .setUsername(result.username())
                    .setRole(result.role())
                    .setReferenceId(result.referenceId())
                    .build());
            responseObserver.onCompleted();
        } catch (Exception e) {
            responseObserver.onError(Status.INTERNAL.withDescription(e.getMessage()).asRuntimeException());
        }
    }

    private AuthResponse toAuthResponse(AuthDomainService.AuthResult result) {
        return AuthResponse.newBuilder()
                .setToken(result.token())
                .setUsername(result.username())
                .setRole(result.role().name())
                .setReferenceId(result.referenceId() != null ? result.referenceId() : 0)
                .build();
    }
}