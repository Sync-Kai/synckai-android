# ML Kit crée ses composants par réflexion : sans leur constructeur, « Traduire » ne marche plus dans la version publiée
-keep class * implements com.google.firebase.components.ComponentRegistrar { <init>(); }
