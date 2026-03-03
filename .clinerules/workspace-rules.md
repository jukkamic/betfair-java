# This is a Java project in VS Code dev container

We're running VS Code on a Windows laptop and in VS Code we have setup a dev container (with the Dev Containers extension to VS Code). 

This project is coded in Java with Spring Boot and built with Gradle.

Gradle can cause issues with it's way of building jars and running classes. Be on the lookout for our web server running old code.

Our program connects to Betfair API and it's purpose is to offer a simple Web UI for the user. 

Betfair documentation for logging in can be found at https://betfair-developer-docs.atlassian.net/wiki/spaces/1smk3cen4v3lu3yomq5qye0ni/pages/2687915/Non-Interactive+bot+login

Reference guide for Betfair API is at https://betfair-developer-docs.atlassian.net/wiki/spaces/1smk3cen4v3lu3yomq5qye0ni/pages/2687473/Reference+Guide

We have already created certificates and they can be found in folder ssl/

## Documentation may be updated as necessary

The documentation in the project's various markdown files is not necessarily current and it is not canonical. It should be updated to reflect the reality that is found in code. However, we don't want to update documentation before we know that the code works so it should be handled as a separate task and not on-the-run while developing.


## Tests

We don't have tests currently. This is a deliberate choice for now. So if there is a logical occasion to add tests then do it but don't actively search for untested code *unless asked to do so*.

