package com.suizo.ps4.viewnode;

public record CurrentUser(
        long userId,
        String username,
        String role,
        int referenceId
) {


    //auth toke is saved here

    public static final String SESSION_TOKEN_KEY = "AUTH_TOKEN";


    public static final String REQUEST_USER_ATTR = "currentUser";



    public boolean isStudent() { return "STUDENT".equals(role); }
    public boolean isFaculty() { return "FACULTY".equals(role); }
    public boolean isAdmin()   { return "ADMIN".equals(role); }
}