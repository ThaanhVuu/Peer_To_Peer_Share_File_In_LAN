plugins {
    java
    application
    id("org.openjfx.javafxplugin") version "0.1.0"
//    id("io.github.goooler.shadow") version "8.1.8"
    id("org.jreleaser") version "1.21.0"
}



group = "dhkthn"
version = "1.0-SNAPSHOT"

repositories {
    mavenCentral()
}

java {
    toolchain {
        languageVersion = JavaLanguageVersion.of(21)
    }
}


tasks.withType<JavaCompile> {
    options.encoding = "UTF-8"
}

javafx {
    version = "21.0.9"
    modules = listOf("javafx.controls", "javafx.fxml")
}

application {
    mainClass.set("ltm.Main")
}

dependencies {
    implementation("io.github.palexdev:materialfx:11.17.0")
    implementation("io.github.cdimascio:java-dotenv:5.2.2")
    implementation("org.kordamp.bootstrapfx:bootstrapfx-core:0.4.0")
    // Logging
    implementation("ch.qos.logback:logback-classic:1.5.22")
    // SQLite Driver
    implementation("org.xerial:sqlite-jdbc:3.51.1.0")
    // https://mvnrepository.com/artifact/org.postgresql/postgresql
    implementation("org.postgresql:postgresql:42.7.8")
    //jbcypt
    implementation("org.mindrot:jbcrypt:0.4")
    // https://mvnrepository.com/artifact/io.github.mkpaz/atlantafx-base
    implementation("io.github.mkpaz:atlantafx-base:2.1.0")
    // https://mvnrepository.com/artifact/com.zaxxer/HikariCP
    implementation("com.zaxxer:HikariCP:7.0.2")


    // 1. compileOnly: Chỉ dùng khi code (không đóng gói vào file jar cuối cùng -> nhẹ hơn)
    compileOnly("org.projectlombok:lombok:1.18.42")
    // 2. annotationProcessor: BẮT BUỘC để Lombok sinh ra code (fix lỗi thiếu Constructor)
    annotationProcessor("org.projectlombok:lombok:1.18.42")
    // ----------------------------------
}