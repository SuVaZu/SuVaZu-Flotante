package mx.suvazu.flotante;
import java.util.*;

/** Reconcile only within an already identified conversation. Retain aliases for local deletion. */
final class MessageMerge {
    static final class Group {
        ChatMessage display;
        final LinkedHashMap<String,ChatMessage> members=new LinkedHashMap<>();
        Group(ChatMessage m){display=m;members.put(m.id,m);}
        void add(Group other){members.putAll(other.members);}
        boolean pending(){return display.handedOff;}
    }
    private static final class Match {
        final Group own,echo;final int priority;final long distance;
        Match(Group o,Group e){own=o;echo=e;priority=ChatMessage.echoPriority(e.display);distance=Math.abs(o.display.time-e.display.time);}
    }
    private MessageMerge(){}
    static List<Group> groups(Collection<ChatMessage> raw){
        // Reposted snapshots retain the exact ID or the structured event identity.
        LinkedHashMap<String,ChatMessage> ids=new LinkedHashMap<>();for(ChatMessage m:raw)ids.put(m.id,m);
        ArrayList<Group> groups=new ArrayList<>();HashMap<String,Group> events=new HashMap<>();
        for(ChatMessage m:ids.values()){
            String key=m.eventKey;Group prior=key.isEmpty()?null:events.get(key);
            if(prior!=null&&!prior.pending()&&!m.handedOff){
                prior.members.put(m.id,m);
                if(prior.display.direction==ChatMessage.UNKNOWN&&m.direction!=ChatMessage.UNKNOWN)prior.display=m;
            }else{
                Group g=new Group(m);groups.add(g);if(!key.isEmpty())events.put(key,g);
            }
        }
        // A fallback preview with no sender can become a structured outgoing event on a later update.
        // Match only exact timestamps, once; never merge incoming or named ambiguous messages.
        Set<Group> fallback=new HashSet<>(),usedKnown=new HashSet<>();
        for(Group unknown:groups){
            ChatMessage u=unknown.display;if(u.direction!=ChatMessage.UNKNOWN||!u.sender.isEmpty()||u.handedOff||!u.eventKey.isEmpty())continue;
            for(Group known:groups){
                ChatMessage k=known.display;if(known==unknown||usedKnown.contains(known)||k.direction!=ChatMessage.OUT||k.handedOff||!ChatMessage.sameText(k,u)||k.time!=u.time)continue;
                known.add(unknown);fallback.add(unknown);usedKnown.add(known);break;
            }
        }
        groups.removeIf(fallback::contains);
        // One-to-one matching: two separate replies with identical text remain two messages.
        HashMap<String,List<Group>> pending=new HashMap<>();
        for(Group x:groups)if(x.pending())pending.computeIfAbsent(ChatMessage.comparableText(x.display.text),k->new ArrayList<>()).add(x);
        ArrayList<Match> candidates=new ArrayList<>();
        for(Group echo:groups)if(!echo.pending()){
            List<Group> possible=pending.get(ChatMessage.comparableText(echo.display.text));if(possible==null)continue;
            for(Group own:possible)if(ChatMessage.replyEcho(own.display,echo.display))candidates.add(new Match(own,echo));
        }
        candidates.sort(Comparator.comparingInt((Match m)->m.priority).thenComparingLong(m->m.distance).thenComparingLong(m->m.own.display.time).thenComparingLong(m->m.echo.display.time));
        Set<Group> usedOwn=new HashSet<>(),usedEcho=new HashSet<>();
        for(Match m:candidates)if(!usedOwn.contains(m.own)&&!usedEcho.contains(m.echo)){
            m.own.add(m.echo);usedOwn.add(m.own);usedEcho.add(m.echo);
        }
        groups.removeIf(usedEcho::contains);
        groups.sort(Comparator.comparingLong(g->g.display.time));return groups;
    }
}
