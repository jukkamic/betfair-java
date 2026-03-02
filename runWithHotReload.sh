#!/bin/bash
# This script runs the app with hot reload enabled
# Changes to Java files will trigger a restart
# Changes to static resources/templates will reload without restart

./gradlew bootRun --continuous --args='--spring.profiles.active=int'
