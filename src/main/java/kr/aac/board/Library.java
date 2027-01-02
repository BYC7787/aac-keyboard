package kr.aac.board;

import android.content.SharedPreferences;
import java.io.IOException;
import org.json.*;
import java.util.*;

/** The catalog is ordered. Deck and pin references always use stable IDs. */
final class Library {
    static final String KEY="library_v1";
    static boolean custom(Cards.Card c){return c.id.startsWith("u");}
    static Cards.Card create(boolean group){
        Cards.Card c=new Cards.Card(new String[]{"u"+UUID.randomUUID(),"",group?"📁":"💬",""});
        c.art="";
        return c;
    }
    static boolean available(Cards.Card c){return !c.hidden && !c.archived;}
    static Cards read(Photos photos,SharedPreferences prefs,boolean edit){
        Cards result=photos.originals();
        String raw=prefs.getString(KEY,null);
        if(raw==null)return result;
        try{
            boolean migrating=CardVault.legacy(raw);
            JSONArray rows=new JSONArray(migrating?raw:CardVault.open(raw));
            Set<String> ids=new HashSet<>();
            ArrayList<Cards.Card> areas=new ArrayList<>();
            for(int i=0;i<rows.length();i++){
                JSONObject item=rows.getJSONObject(i);
                Cards.Card a=decode(item,ids);
                boolean shelf=a.id.equals(result.bank.id);
                JSONArray children=item.getJSONArray("cards");
                for(int j=0;j<children.length();j++){
                    Cards.Card c=decode(children.getJSONObject(j),ids);
                    if(shelf){
                        if(edit)result.bank.children.add(c);
                        continue;
                    }
                    if(edit || available(c) && c.ready())a.children.add(c);
                }
                if(!shelf && (edit || available(a) && !a.children.isEmpty()))areas.add(a);
            }
            for(Cards.Card a:result.areas){
                if(!ids.contains(a.id))throw new JSONException("Missing group");
                for(Cards.Card c:a.children)if(!ids.contains(c.id))throw new JSONException("Missing word");
            }
            if(areas.isEmpty())throw new JSONException("Empty catalog");
            if(migrating){
                String encrypted=CardVault.seal(raw);
                photos.migratePhotos();
                if(!prefs.edit().putString(KEY,encrypted).commit())throw new IOException();
            }
            result.areas.clear();
            result.areas.addAll(areas);
        }catch(JSONException | IOException bad){
            // Never let the editor replace inaccessible cards with the default collection.
            if(edit)throw new IllegalStateException("Card data unavailable");
            photos.unavailable();
        }
        return result;
    }
    private static Cards.Card decode(JSONObject o,Set<String> ids)throws JSONException{
        Cards.Card c=new Cards.Card(new String[]{o.getString("id"),"",o.getString("emoji"),o.getString("label")});
        c.phrase=o.getString("phrase");
        c.art=o.getString("art");
        c.photo=o.getString("photo");
        c.preset=o.optInt("preset",-1);
        c.personal=o.optBoolean("personal") || (!o.has("cards") && !c.label.equals(c.phrase));
        c.hidden=o.optBoolean("hidden");
        c.archived=o.optBoolean("archived");
        if(!ids.add(c.id) || !c.photo.matches("(|aac-[a-f0-9-]+[.]jpg)") || !c.art.matches("[0-9]*"))
            throw new JSONException("Invalid reference");
        return c;
    }
    private static JSONObject encode(Cards.Card c)throws JSONException{
        return new JSONObject().put("id",c.id).put("label",c.label).put("phrase",c.phrase)
            .put("emoji",c.emoji).put("art",c.art).put("photo",c.photo)
            .put("preset",c.preset).put("personal",c.personal).put("hidden",c.hidden).put("archived",c.archived);
    }
    static String encode(Cards data){
        try{
            JSONArray rows=new JSONArray();
            List<Cards.Card> containers=new ArrayList<>(data.areas);
            if(!data.bank.children.isEmpty())containers.add(data.bank);
            for(Cards.Card group:containers){
                JSONArray words=new JSONArray();
                for(Cards.Card c:group.children)words.put(encode(c));
                rows.put(encode(group).put("cards",words));
            }
            return rows.toString();
        }catch(JSONException e){throw new IllegalStateException(e);}
    }
}
