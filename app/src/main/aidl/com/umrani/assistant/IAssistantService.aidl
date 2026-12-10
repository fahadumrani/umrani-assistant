// IAssistantService.aidl
package com.umrani.assistant;

// User service interface hosted by Shizuku (runs with shell privileges).
interface IAssistantService {
    // Runs a shell command and returns its combined output.
    String exec(String command);

    // Shizuku user-service destroy transaction; the process exits.
    void destroy();
}
