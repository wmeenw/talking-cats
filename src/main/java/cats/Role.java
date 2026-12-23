package cats;

/** What a cat does, and what it says out loud. Fixed phrases only: task texts never leave the computer. */
enum Role {
    TUTOR("Let's go step by step.", "Lesson finished. Your turn to try."),
    SECURITY("Checking the locks.", "Security check is done."),
    REVIEWER("Let me look at this code.", "Review is done. I have opinions."),
    DEBUGGER("I smell a bug.", "Bug hunt is over. Come and see."),
    TESTER("Time to break something.", "Test run finished. Check the report."),
    DESIGNER("Hmm, this needs more pink.", "The design is ready. Please say it's pretty."),
    RESEARCHER("Going to the library.", "I'm back with my notes."),
    EDITOR("Handing me a text? Purr-fect.", "The text is ready to read."),
    CODER("Paws on the keyboard.", "My code is ready for review."),
    DIRECTOR("Good morning, office.", "The office is done for today."),
    HELPER("I'm on it.", "Finished. Coffee time.");

    static final String QUESTION = "Meow? I need your answer.";

    final String start;
    final String done;

    Role(String start, String done) {
        this.start = start;
        this.done = done;
    }

    /** Agent names look like "po-cpp-coder", "office-reviewer" or "general-purpose". */
    static Role of(String kind) {
        if (kind.contains("tutor")) return TUTOR;
        if (kind.contains("security")) return SECURITY;
        if (kind.contains("reviewer")) return REVIEWER;
        if (kind.contains("debugger")) return DEBUGGER;
        if (kind.contains("tester")) return TESTER;
        if (kind.contains("designer")) return DESIGNER;
        if (kind.contains("researcher")) return RESEARCHER;
        if (kind.contains("editor")) return EDITOR;
        if (kind.contains("coder")) return CODER;
        if (kind.contains("director")) return DIRECTOR;
        return HELPER;
    }
}
