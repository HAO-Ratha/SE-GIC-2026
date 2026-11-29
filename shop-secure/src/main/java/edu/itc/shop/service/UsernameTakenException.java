package edu.itc.shop.service;

public class UsernameTakenException extends RuntimeException {

	public UsernameTakenException(String username) {
		this(username, null);
	}

	public UsernameTakenException(String username, Throwable cause) {
		super("Username is already taken: " + username, cause);
	}
}
