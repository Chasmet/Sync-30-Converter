# Clé d’importation de Sync 30 Converter

Cette sauvegarde concerne le package Android `com.sync30.converter` de Sync 30 Numérique. Le certificat public `upload-certificate.pem` identifie la clé servant à signer les AAB remis à Google Play.

| Élément | Valeur |
| --- | --- |
| Alias | `converter-upload` |
| Algorithme | RSA 4096 bits |
| SHA-256 du certificat DER | `3E:0F:80:CC:A1:91:F4:9D:19:9F:69:21:5F:2E:67:A6:CB:3C:3B:FC:60:1D:02:CD:B2:BE:A8:AF:C9:D4:CF:17` |
| SHA-256 du fichier JKS restauré | `e829349ed9b2eb3d341c0b4ff80fe1f7161caaf2c97d8ad01b6834690fffe551` |
| SHA-256 de l’archive chiffrée | `d749e6c002dabaf0d3b29c67094d6a57547c72e27ea2e44a41b0becea8469697` |

## Restaurer sur un ordinateur de confiance

1. Récupérer les quatre fichiers de ce dossier et ouvrir le fichier privé de récupération remis au titulaire.
2. Vérifier le SHA-256 de `converter-upload.encrypted.json` avec `sha256sum` ou `Get-FileHash -Algorithm SHA256`.
3. Sur un ordinateur disposant de Python 3 et de la bibliothèque `cryptography`, exécuter la commande ci-dessous. Saisir le code de récupération à l’invite masquée. Le dossier de destination doit être nouveau, sur un volume privé et chiffré. Sous Windows, protéger aussi l’accès au dossier avec les autorisations du compte.

   ```sh
   python restore.py converter-upload.encrypted.json converter-prive
   ```

4. Les fichiers `converter-upload.jks`, `store.pass` et `key.pass` apparaissent dans le dossier privé. Contrôler à nouveau le SHA-256 du JKS et le certificat.

   ```sh
   keytool -list -v -alias converter-upload -keystore converter-prive/converter-upload.jks -storepass:file converter-prive/store.pass
   ```

Le fichier JSON protège le JKS et ses deux mots de passe par AES-256-GCM avec une clé aléatoire de 256 bits. Le titulaire garde le code de récupération séparément et peut réaliser une copie physique hors ligne. Les données privées restaurées appartiennent au coffre de signature. Conserver le certificat de distribution de Google Play séparément lorsqu’il est disponible.
