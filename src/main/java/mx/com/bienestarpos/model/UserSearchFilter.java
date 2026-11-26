package mx.com.bienestarpos.model;

public record UserSearchFilter(String query, UserRole role, Boolean active) { }
