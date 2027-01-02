package kr.aac.board;

import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import android.util.AtomicFile;
import android.util.Base64;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.security.*;
import java.util.Arrays;
import javax.crypto.*;
import javax.crypto.spec.GCMParameterSpec;

/** One non-exportable key per app installation. Never replace a missing key on a read. */
final class CardVault {
    private static final String ALIAS="aac.cards.v1";
    private static final String PREFIX="aac1:";
    private static final int IV_LENGTH=12;
    private static SecretKey cached;

    private static synchronized SecretKey key(boolean create) throws GeneralSecurityException, IOException {
        if(cached!=null)return cached;
        KeyStore store=KeyStore.getInstance("AndroidKeyStore");
        store.load(null);
        SecretKey existing=(SecretKey)store.getKey(ALIAS,null);
        if(existing!=null)return cached=existing;
        if(!create)throw new IOException("Card key unavailable");
        KeyGenerator gen=KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES,"AndroidKeyStore");
        gen.init(new KeyGenParameterSpec.Builder(ALIAS,
                KeyProperties.PURPOSE_ENCRYPT | KeyProperties.PURPOSE_DECRYPT)
                .setKeySize(256).setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).build());
        return cached=gen.generateKey();
    }

    // The provider generates a fresh IV. Bind each photo to its own file name.
    private static byte[] crypt(boolean seal,String name,byte[] data) throws IOException {
        try {
            Cipher cipher=Cipher.getInstance("AES/GCM/NoPadding");
            byte[] aad=(PREFIX+name).getBytes(StandardCharsets.UTF_8);
            if(seal){
                cipher.init(Cipher.ENCRYPT_MODE,key(true));
                cipher.updateAAD(aad);
                byte[] iv=cipher.getIV();
                if(iv.length!=IV_LENGTH)throw new IOException();
                byte[] body=cipher.doFinal(data);
                byte[] out=Arrays.copyOf(iv,IV_LENGTH+body.length);
                System.arraycopy(body,0,out,IV_LENGTH,body.length);
                return out;
            }
            if(data.length<IV_LENGTH+16)throw new IOException();
            cipher.init(Cipher.DECRYPT_MODE,key(false),new GCMParameterSpec(128,data,0,IV_LENGTH));
            cipher.updateAAD(aad);
            return cipher.doFinal(data,IV_LENGTH,data.length-IV_LENGTH);
        } catch(GeneralSecurityException | RuntimeException e){
            throw new IOException("Card storage unavailable",e);
        }
    }

    static boolean legacy(String data){return data.startsWith("[");}

    static String open(String data) throws IOException {
        if(!data.startsWith(PREFIX))throw new IOException();
        try {
            byte[] sealed=Base64.decode(data.substring(PREFIX.length()),Base64.NO_WRAP);
            return new String(crypt(false,Library.KEY,sealed),StandardCharsets.UTF_8);
        } catch(IllegalArgumentException e){throw new IOException();}
    }

    static String seal(String data) throws IOException {
        byte[] sealed=crypt(true,Library.KEY,data.getBytes(StandardCharsets.UTF_8));
        String encoded=PREFIX+Base64.encodeToString(sealed,Base64.NO_WRAP);
        if(!data.equals(open(encoded)))throw new IOException();
        return encoded;
    }

    static byte[] photo(File file) throws IOException {
        return decodePhoto(file,new AtomicFile(file).readFully());
    }

    private static byte[] decodePhoto(File file,byte[] bytes) throws IOException {
        if(bytes.length==0 || bytes[0]!=1)throw new IOException();
        return crypt(false,file.getName(),Arrays.copyOfRange(bytes,1,bytes.length));
    }

    static void writePhoto(File file,byte[] jpeg) throws IOException {
        byte[] sealed=crypt(true,file.getName(),jpeg);
        if(!Arrays.equals(jpeg,crypt(false,file.getName(),sealed)))throw new IOException();
        AtomicFile target=new AtomicFile(file);
        FileOutputStream out=target.startWrite();
        try {
            out.write(1);
            out.write(sealed);
            target.finishWrite(out);
        } catch(IOException e){
            target.failWrite(out);
            throw e;
        }
    }

    // Also handles an interrupted migration with a mix of old JPEGs and encrypted files.
    static void migratePhotos(File dir) throws IOException {
        File[] files=dir.listFiles();
        if(files==null)throw new IOException();
        // Older Android versions can leave only a .bak after a power loss.
        for(File file:files){
            if(file.getName().matches("aac-[a-f0-9-]+[.]jpg[.]bak")){
                new AtomicFile(new File(dir,file.getName().replace(".bak",""))).readFully();
            }
        }
        files=dir.listFiles();
        if(files==null)throw new IOException();
        for(File file:files){
            if(!file.getName().matches("aac-[a-f0-9-]+[.]jpg"))continue;
            byte[] data=new AtomicFile(file).readFully();
            if(data.length>=3 && data[0]==-1 && data[1]==-40 && data[2]==-1){
                writePhoto(file,data);
                if(!Arrays.equals(photo(file),data))throw new IOException();
            }else decodePhoto(file,data);
        }
    }
}