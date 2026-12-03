# Mutation Testing Tool Configurations

## 1. PIT (JVM / Gradle Kotlin DSL)

```kotlin
plugins {
    id("info.solidsoft.pitest") version "1.15.0"
}

pitest {
    junit5PluginVersion.set("1.2.1")
    targetClasses.set(listOf("com.example.*"))
    mutators.set(listOf("STRONGER"))
    mutationThreshold.set(70)
    outputFormats.set(listOf("XML", "HTML"))
    timestampedReports.set(false)
    excludedMethods.set(listOf("toString", "hashCode"))
}
```

## 2. Stryker.NET (`stryker-config.json`)

```json
{
  "stryker-config": {
    "mutation-level": "Standard",
    "thresholds": {
      "high": 85,
      "low": 70,
      "break": 70
    },
    "reporters": [
      "json",
      "cleartext"
    ]
  }
}
```

## 3. go-mutesting (`mutesting.sh`)

```sh
#!/bin/sh
set -eu
go-mutesting ./... > mutesting-report.txt
```
