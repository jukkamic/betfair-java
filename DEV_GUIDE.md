# Development Guide

## Fast Development Workflow

### Option 1: Standard Mode (Best for most cases)
```bash
./gradlew bootRun
```
- Template changes reload automatically (instant)
- Static files reload automatically (instant)
- Java changes require manual restart

### Option 2: Continuous Mode (Auto-restart on Java changes)
```bash
chmod +x runWithHotReload.sh
./runWithHotReload.sh
```
- Watches for file changes
- Auto-restarts application when Java files change
- Templates still reload instantly

### Option 3: Build Once & Run (Fastest for testing)
```bash
./gradlew build -x test
java -jar build/libs/*.jar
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
To use the real Betfair API:

1. **Create a production profile** (`application-prod.properties`):
```properties
betfair.mock.enabled=false
betfair.username=your_betfair_username
betfair.password=your_betfair_password
betfair.api-key=your_betfair_api_key
betfair.certificate-path=/path/to/ssl
```

2. **Run with production profile**:
```bash
./gradlew bootRun --args='--spring.profiles.active=prod'
```

Or run normally (just set properties in `application.properties`).

### Switching Between Modes

| Command | Mode |
|---------|-------|
| `./gradlew bootRun` | Mock (default) |
| `./gradlew bootRun --args='--spring.profiles.active=prod'` | Real API |
| Set `betfair.mock.enabled=false` in application.properties | Real API |

## Troubleshooting

### Build still slow?
1. Stop the daemon: `./gradlew --stop`
2. Clear Gradle cache: `rm -rf ~/.gradle/caches`
3. Restart: `./gradlew bootRun`

### Hot reload not working?
1. Ensure `spring.devtools.restart.enabled=true` in application.properties
2. Check you're editing files in `src/main`, not `build`
3. Try Option 2 (continuous mode) for Java changes

### Memory issues?
1. Stop daemon: `./gradlew --stop`
2. Edit `gradle.properties` and reduce `-Xmx2048m` to `-Xmx1024m`
