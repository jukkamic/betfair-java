# Development Guide

## Fast Development Workflow

### Option 1: Standard Mode (Mock API - Best for UI development)
```bash
./gradlew bootRun
```
- Template changes reload automatically (instant)
- Static files reload automatically (instant)
- Java changes require manual restart
- **Uses mock Betfair API** - no credentials needed

### Option 2: Hot Reload with Real API (Integration mode)
```bash
chmod +x runWithHotReload.sh
./runWithHotReload.sh
```
or
```bash
chmod +x bootRunContinuous.sh
./bootRunContinuous.sh
```
- **Uses real Betfair API** (requires credentials in `.env`)
- Auto-restarts application when Java files change
- Templates still reload instantly
- Best for testing against actual Betfair API

### Option 3: Build Once & Run (Fastest for testing)
```bash
./gradlew build -x test
java -jar build/libs/*.jar
```

## Profiles Overview

| Profile | API Mode | Database | Use Case |
|---------|----------|----------|----------|
| (default) | Mock | H2 in-memory | UI development, testing |
| `int` | Real API | H2 in-memory | Integration testing with real Betfair API |
| `prod` | Real API | Persistent DB | Production (for future use) |

### Using the `int` Profile

The `int` profile is designed for integration testing with the real Betfair API while keeping development-friendly settings:

**Configuration (`application-int.properties`):**
```properties
betfair.mock.enabled=false
spring.datasource.url=jdbc:h2:mem:testdb  # In-memory for fast restarts
spring.devtools.restart.enabled=true       # Hot reload enabled
spring.thymeleaf.cache=false              # Instant template reload
```

**Start with int profile:**
```bash
./gradlew bootRun --args='--spring.profiles.active=int'
```
Or use the convenience scripts:
```bash
./runWithHotReload.sh
# or
./bootRunContinuous.sh
```

### Using the `prod` Profile

For future production use (currently a placeholder for professional appearance):

**Configuration (`application-prod.properties`):**
```properties
betfair.mock.enabled=false
betfair.username=your_betfair_username
betfair.password=your_betfair_password
betfair.api-key=your_betfair_api_key
betfair.certificate-path=/path/to/ssl
# Persistent database configuration would go here
```

## Performance Optimizations Applied

### Gradle Build Optimizations (gradle.properties)
- **Parallel execution**: Build multiple modules simultaneously
- **Build caching**: Reuse previous build outputs
- **Daemon**: Keep Gradle process running between builds
- **VFS watch**: Monitor file system for faster incremental builds
- **Configure on demand**: Only configure necessary projects

### Spring DevTools Configuration
- **Template cache disabled**: Thymeleaf templates reload instantly
- **Live reload enabled**: Browser auto-refresh on static file changes
- **Restart enabled**: Fast restart on Java class changes

### Hot Reload Behavior
| Change Type | Reload Speed | Restart Required |
|-------------|--------------|----------------|
| HTML/Templates | Instant (<1s) | No |
| CSS/JS | Instant (<1s) | No |
| Java files | Fast (~2-3s) | Yes |
| Application properties | Fast (~2-3s) | Yes |

## First Run Tips

### First startup is always slower
- Dependencies need to be downloaded
- Daemon needs to initialize
- **Second startup** will be **much faster** (3-5x improvement)

### Check if daemon is running
```bash
./gradlew --status
```

### Stop daemon to free memory
```bash
./gradlew --stop
```

## Betfair API Configuration

### Using Mock Services (Default)
By default, the application uses mock Betfair API services:
- **No API credentials needed**
- **No network calls**
- **Perfect for development and testing**
- Mock data returns results for: "detroit" or "freiburg"

Configuration (default in `application.properties`):
```properties
betfair.mock.enabled=true
```

### Using Real Betfair API
To use the real Betfair API with the `int` profile:

1. **Create a `.env` file** in the project root:
```bash
BETFAIR_USERNAME=your_betfair_username
BETFAIR_PASSWORD=your_betfair_password
BETFAIR_API_KEY=your_betfair_api_key
BETFAIR_CERT_PATH=/path/to/ssl/certificate
```

2. **Run with int profile:**
```bash
./runWithHotReload.sh
```

### Switching Between Modes

| Command | API Mode | Profile |
|---------|----------|---------|
| `./gradlew bootRun` | Mock | default |
| `./runWithHotReload.sh` | Real API | int |
| `./bootRunContinuous.sh` | Real API | int |
| `./gradlew bootRun --args='--spring.profiles.active=int'` | Real API | int |
| `./gradlew bootRun --args='--spring.profiles.active=prod'` | Real API | prod |
| Set `betfair.mock.enabled=false` in application.properties | Real API | current profile |

## Troubleshooting

### Build still slow?
1. Stop the daemon: `./gradlew --stop`
2. Clear Gradle cache: `rm -rf ~/.gradle/caches`
3. Restart: `./gradlew bootRun`

### Hot reload not working?
1. Ensure `spring.devtools.restart.enabled=true` in application.properties
2. Check you're editing files in `src/main`, not `build`
3. Try using `./runWithHotReload.sh` or `./bootRunContinuous.sh` for Java changes

### Event types showing 0 in int profile?
1. Check console for service initialization: Look for "RealBetfairApiService initialized"
2. Verify `.env` file exists and has valid credentials
3. Check API response logs for authentication errors
4. Ensure you're using the `int` profile (not default)

### Memory issues?
1. Stop daemon: `./gradlew --stop`
2. Edit `gradle.properties` and reduce `-Xmx2048m` to `-Xmx1024m`
