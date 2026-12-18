# healenium-web
Self-healing library for Selenium Web-based tests

[![Maven Central](https://img.shields.io/maven-central/v/com.epam.healenium/healenium-web.svg?label=Maven%20Central)](https://search.maven.org/search?q=g:%22com.epam.healenium%22%20AND%20a:%22healenium-web%22)
[![Build Status](https://github.com/healenium/healenium-web/actions/workflows/build.yml/badge.svg?branch=master)](https://github.com/healenium/healenium-web/actions/workflows/build.yml)
</br>
 [![@healenium](https://img.shields.io/badge/Telegram-%40healenium-orange.svg)](https://t.me/healenium)<br />
⇧ Join us! ⇧
## How to start

### 0. Start hlm-backend by [instruction](https://github.com/healenium/healenium-backend)

### 0.1 Add dependency

for Gradle projects:
``` 
dependencies {
    compile group: 'com.epam.healenium', name: 'healenium-web', version: '3.2.5'
}
```

for Maven projects:
``` 
<dependency>
	<groupId>com.epam.healenium</groupId>
	<artifactId>healenium-web</artifactId>
	<version>3.2.5</version>
</dependency>
```
### 1. Init driver instance of SelfHealingDriver
``` 
//declare delegate
WebDriver delegate = new ChromeDriver();
//create Self-healing driver
SelfHealingDriver driver = SelfHealingDriver.create(delegate);
 ```
### 2. Specify custom healing config file healenium.properties under test/resources directory, ex.:
``` 
recovery-tries = 1
score-cap = 0.5
heal-enabled = true
hlm.server.url = http://localhost:7878
hlm.imitator.url = http://localhost:8000
 ```
> recovery-tries - list of proposed healed locators

> heal-enabled - flag to enable or disable healing.
Also you can set this value via -D or System properties, for example to turn off healing for current test run: -Dheal-enabled=false

> score-cap - score value to enable healing with predefined probability of match (0.5 means that healing will be performed for new healed locators where probability of match with target one is >=50% )

> heal-verify - optional identity check of the healed element against the element stored from the last successful run (role, type, accessible name, field name, link target, enclosing row and form). `off` (default) - no check; `report` - a probable wrong element is logged as WARN and the heal is still used; `strict` - a probable wrong element is not used and the original NoSuchElementException is thrown. Can be set via -D as well, for example -Dheal-verify=strict

> heal-verify-name-change - how heal-verify treats a changed accessible name when nothing else differs. `uncertain` (default) - the heal is reported as UNCERTAIN and, in `strict` mode, still used: releases often reword labels on the same control ("Login button" -> "Log in"). `mismatch` - a changed name on an interactive element is enough to reject the heal in `strict` mode. Can be set via -D as well, for example -Dheal-verify-name-change=mismatch

> hlm.server.url - ip:port or name where hlm-backend instance is installed

> hlm.imitator.url - ip:port or name where imitate instance is installed

### 3. Simply use standard By/@FindBy to locate your elements
```
@FindBy(xpath = "//button[@type='submit']")
private WebElement testButton;
...
public void clickTestButton() {
     driver.findElement(By.cssSelector(".test-button")).click();
}
```
### 4. To disable healing for some element you can use @DisableHealing annotation over the method where element is called. Ex: If you want to verify that element is not present on the page.
```
@DisableHealing
public boolean isButtonPresent() {
    try {
        return driver.findElement(By.cssSelector(".test-button")).isDisplayed();
    } catch (NoSuchElementException e) {
        return false;
    }
}
```
### 5. Add [hlm-report-gradle](https://github.com/healenium/healenium-report-gradle) or [hlm-report-mvn](https://github.com/healenium/healenium-report-mvn) plugin to enable reporting
### 6. Add [hlm-idea](https://github.com/healenium/healenium-idea) plugin to enable locator updates in your TAF code
### 7. Run tests as usual using Maven mvn clean test or Gradle ./gradlew clean test
