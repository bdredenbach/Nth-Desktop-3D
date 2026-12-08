package com.nth.desktop3d;

import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.Test;
import static org.junit.Assert.assertEquals;

public class DrawerSuggestionsTest {
    private AppCatalog.Entry app(String key,long installed){
        AppCatalog.Entry app=new AppCatalog.Entry(key,key,null,null,null);
        app.installed=installed;
        return app;
    }

    @Test public void updatesReorderTheNewTabWithoutResettingLaunchHistory(){
        AppCatalog.Entry old=app("old@0",1), fresh=app("fresh@0",5);
        old.updated=6;
        List<AppCatalog.Entry> apps=Arrays.asList(fresh,old);
        Map<String,Long> history=new HashMap<>();
        history.put("count:old@0:1",2L);
        assertEquals(Arrays.asList(old,fresh),DrawerSuggestions.NEW.top(apps,history));
        assertEquals(Arrays.asList(old),DrawerSuggestions.FREQUENT.top(apps,history));
    }

    @Test public void ranksUsageAndInstallsIndependentlyForEachProfile(){
        AppCatalog.Entry personal=app("books@0",1), work=app("books@10",3), clock=app("clock@0",2);
        List<AppCatalog.Entry> apps=Arrays.asList(personal,work,clock,app("builtin:notes",99));
        Map<String,Long> history=new HashMap<>();
        history.put("count:books@0:1",8L);
        history.put("last:books@0:1",10L);
        history.put("count:clock@0:2",2L);
        history.put("last:clock@0:2",20L);
        history.put("count:books@10:2",80L); // Previous installation.
        assertEquals(Arrays.asList(clock,personal),DrawerSuggestions.RECENT.top(apps,history));
        assertEquals(Arrays.asList(personal,clock),DrawerSuggestions.FREQUENT.top(apps,history));
        assertEquals(Arrays.asList(work,clock,personal),DrawerSuggestions.NEW.top(apps,history));
    }
}
