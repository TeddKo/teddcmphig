plugins {
    id("com.vanniktech.maven.publish")
}

/**
 * Maven Central 배포 공통 설정. 서명은 signingInMemoryKey 속성이 있을 때만 적용.
 */
mavenPublishing {
    publishToMavenCentral()
    if (providers.gradleProperty("signingInMemoryKey").isPresent) signAllPublications()
    pom {
        url.set("https://github.com/TeddKo/teddcmphig")
        inceptionYear.set("2026")
        licenses {
            license {
                name.set("The Apache License, Version 2.0")
                url.set("https://www.apache.org/licenses/LICENSE-2.0.txt")
                distribution.set("repo")
            }
        }
        developers {
            developer {
                id.set("TeddKo")
                name.set("TeddKo")
                url.set("https://github.com/TeddKo")
            }
        }
        scm {
            url.set("https://github.com/TeddKo/teddcmphig")
            connection.set("scm:git:git://github.com/TeddKo/teddcmphig.git")
            developerConnection.set("scm:git:ssh://git@github.com/TeddKo/teddcmphig.git")
        }
    }
}
