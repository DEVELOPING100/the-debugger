package ca.unb.labline.service;

/** The user is not allowed to do this instructor action on this course or session (403). */
public class InstructorActionNotAllowedException extends RuntimeException {

    public InstructorActionNotAllowedException(String message) {
        super(message);
    }
}
