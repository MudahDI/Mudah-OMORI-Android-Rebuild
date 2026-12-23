package com.cafeed28.omori;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** PC achievement catalogue based on the OMORI Wiki list (84 entries). */
public final class OmoriAchievementCatalog {
    public static final class Item {
        public final String id, category, name, description;
        public final boolean hidden;
        Item(String id, String category, String name, String description) {
            this.id = id; this.category = category; this.name = name; this.description = description;
            // Steam exposes only these two achievements by default; the other 82 are secret.
            this.hidden = !("story_good_morning".equals(id) || "story_oyasumi".equals(id));
        }
    }

    private static final String[][] DATA = {
        // Story (9)
        {"story_good_morning","Story","Good Morning!","Bangun pada pagi hari."},
        {"story_oyasumi","Story","Oyasumi.","Pergi tidur setelah hari yang panjang."},
        {"story_alt_f4","Story","Alt+F4","Kalahkan Download Window."},
        {"story_space_boyfriend","Story","See you, Space Boyfriend...","Kalahkan Space Ex-Boyfriend."},
        {"story_sweetheart","Story","OHOHOHOHO!!","Kalahkan Sweetheart."},
        {"story_jawsum","Story","Buy high, sell low.","Kalahkan Mr. Jawsum."},
        {"story_pluto","Story","When I flex, I feel my best!","Kalahkan Pluto (Expanded)."},
        {"story_slime_girls","Story","Slime Time is Over!","Kalahkan Slime Girls."},
        {"story_humphrey","Story","Whale done.","Kalahkan Humphrey."},

        // Neutral (39)
        {"neutral_other_ending","Neutral","There's something behind you...","Dapatkan ending alternatif."},
        {"neutral_green_thumb","Neutral","Green Thumb","Hidupkan kembali tanaman di kebun Basil."},
        {"neutral_butt_certificate","Neutral","So majestic... so beautiful...","Terbangkan Butt Certificate di Cattail Field."},
        {"neutral_recycling","Neutral","Recycling is a concept.","Dapatkan seluruh hadiah dari mesin daur ulang."},
        {"neutral_big_idea","Neutral","WHAT'S THE BIG IDEA!?!?","Temukan dan ajak bicara Lone Mole."},
        {"neutral_lol_sword","Neutral","xD","Dapatkan LOL Sword."},
        {"neutral_christmas","Neutral","Christmas Crusher","Hancurkan pohon Natal."},
        {"neutral_spring","Neutral","Spring Sympathizer","Pilih Spring Mole."},
        {"neutral_summer","Neutral","Summer Sympathizer","Pilih Summer Mole."},
        {"neutral_fall","Neutral","Fall Sympathizer","Pilih Fall Mole."},
        {"neutral_winter","Neutral","Winter Sympathizer","Pilih Winter Mole."},
        {"neutral_sous_chef","Neutral","AWEKJRLKJFLKASNFAWIJGA WEFJAWEKFJAKFAASJFKA!","Dapatkan achievement terkait Sous Chef pertama."},
        {"neutral_critics","Neutral","Everyone's a critic.","Tonton seluruh film di Sweetheart's Castle."},
        {"neutral_professionals","Neutral","As expected from professionals!","Selesaikan latihan paduan suara Sprout Mole dengan hasil sempurna."},
        {"neutral_orange_joe","Neutral","Hope and Vigor!","Selesaikan quest Orange Joe."},
        {"neutral_chosen_one","Neutral","The Chosen One","Selesaikan quest Rain Town dengan memilih katup yang tepat."},
        {"neutral_chicken","Neutral","Ain't nobody here but us chickens.","Kalahkan Chicken? di Dino's Dig."},
        {"neutral_currency","Neutral","The currency of the future...","Tukarkan Clams menjadi Clems."},
        {"neutral_ghost_party","Neutral","Ghost Party!","Adakan pesta hantu."},
        {"neutral_good_dog_question","Neutral","Good Dog?","Beri perhatian kepada seluruh makhluk di area Marina."},
        {"neutral_tofu","Neutral","Mmm... SWEETHEART, I mean, TOFU.","Miliki 99 Tofu sekaligus."},
        {"neutral_bunny_exterminator","Neutral","Bunny Exterminator","Kalahkan 100 Bunny."},
        {"neutral_squizzard","Neutral","Squizzard Exterminator","Kalahkan 100 Squizzard."},
        {"neutral_rococo","Neutral","THANK YOU! THANK YOU! THANK YOU!","Minta Rococo membuat satu karya seni."},
        {"neutral_patron","Neutral","Patron of the Arts","Minta Rococo membuat seluruh karya seninya."},
        {"neutral_friendship","Neutral","Power of Friendship!","Gunakan Release Energy dalam pertarungan."},
        {"neutral_bread","Neutral","One for the Road","Dapatkan Bread dengan Bread Slice."},
        {"neutral_kite_kid","Neutral","Perfect Weather Conditions","Kalahkan Kite Kid."},
        {"neutral_gwahahaha","Neutral","GWAHAHAHA!!","Kalahkan ???."},
        {"neutral_earth","Neutral","Goodbye, World!","Kalahkan The Earth."},
        {"neutral_unbread_twins","Neutral","Ohoooooooooo...","Kalahkan Unbread Twins."},
        {"neutral_roboheart","Neutral","The First Law","Kalahkan Roboheart."},
        {"neutral_minty_fresh","Neutral","Minty Fresh","Sikat gigi setiap hari yang tersedia."},
        {"neutral_good_dog","Neutral","Good Dog","Beri perhatian kepada seekor anjing."},
        {"neutral_littering","Neutral","Littering is bad, recycling is better.","Buang sebuah item dari inventaris."},
        {"neutral_rip","Neutral","R.I.P.","Baca seluruh batu nisan di ruang pengembang."},
        {"neutral_clever","Neutral","You think you're clever, huh...","Masukkan nama khusus saat memulai permainan."},
        {"neutral_scarethrow","Neutral","They call me SCARETHROW.","Dengarkan seluruh ocehan Mr. Scarethrow."},
        {"neutral_all","Neutral","It's all a dream...","Dapatkan seluruh achievement lainnya."},

        // Sunny Route (21)
        {"sunny_good_ending","Sunny Route","One more day...","Dapatkan good ending."},
        {"sunny_bad_ending","Sunny Route","Close your eyes...","Dapatkan bad ending."},
        {"sunny_high_five","Sunny Route","Up high...","Terima high-five Kel."},
        {"sunny_down_low","Sunny Route","Down low...","Terima ketiga high-five Kel."},
        {"sunny_too_slow","Sunny Route","Too slow!","Tolak salah satu high-five Kel."},
        {"sunny_twenty","Sunny Route","I'll just take that...","Ambil uang dari lemari Kel."},
        {"sunny_jobs","Sunny Route","It's honest work.","Selesaikan seluruh pekerjaan paruh waktu setidaknya sekali."},
        {"sunny_pizza","Sunny Route","Against all odds...","Dapatkan nilai sempurna saat mengantar pizza."},
        {"sunny_quit_job","Sunny Route","That can't be good for business.","Keluar di tengah pekerjaan paruh waktu."},
        {"sunny_good_company","Sunny Route","Good Company","Hadiri pesta rumah baru Sean dan Karen."},
        {"sunny_math","Sunny Route","Math Whiz","Selesaikan lembar matematika tanpa kesalahan."},
        {"sunny_grammar","Sunny Route","Grammar Whiz","Selesaikan lembar tata bahasa tanpa kesalahan."},
        {"sunny_cat","Sunny Route","Tummy Full of Fish","Beri makan kucing liar setiap pagi dan sore."},
        {"sunny_nerd","Sunny Route","NEEERRRDDDDD!!!","Kalah dalam pertarungan melawan Kim dan Vance."},
        {"sunny_self_defense","Sunny Route","The Art of Self-defense","Selesaikan encounter khusus Hooligans."},
        {"sunny_bees","Sunny Route","Bees?","Mulai pertarungan dengan sarang lebah."},
        {"sunny_music","Sunny Route","Music Connoisseur Of Sorts","Masukkan seluruh lagu ke jukebox Gino's."},
        {"sunny_pet_rock","Sunny Route","The Very Best","Kalahkan juara Pet Rock."},
        {"sunny_recyclepath","Sunny Route","Reduce, reuse, and recycle!","Kalahkan Recyclepath."},
        {"sunny_loved","Sunny Route","Universally Loved","Terima seluruh bunga di rumah sakit."},
        {"sunny_mari_flowers","Sunny Route","When she was here...","Berikan bunga kepada Mari."},

        // Omori Route (15)
        {"omori_good_boy","Omori Route","Good Boy","Selesaikan daftar tugas."},
        {"omori_gator_statues","Omori Route","A Bit Less Lonely","Pesan seluruh patung Gator Guy."},
        {"omori_fish_song","Omori Route","Take Me to The River!","Biarkan ikan plastik menyelesaikan lagunya."},
        {"omori_castle","Omori Route","Welcome Home","Terima kekuatan Keeper of the Castle."},
        {"omori_flower_crown","Omori Route","I'll cherish you all forever.","Dapatkan Flower Crown dari Basil."},
        {"omori_picnics","Omori Route","Anytime is a good time for a picnic!","Pulihkan party di seluruh picnic Mari."},
        {"omori_mirrors","Omori Route","We'll always be there for you, OMORI.","Kunjungi seluruh cermin di Headspace."},
        {"omori_telescopes","Omori Route","The view is pretty nice...","Lihat melalui seluruh teleskop."},
        {"omori_space_husband","Omori Route","See you, Space Husband...","Kalahkan Space Ex-Husband."},
        {"omori_brightest_stars","Omori Route","The Brightest Stars","Kalahkan Pluto dan The Earth."},
        {"omori_mutantheart","Omori Route","Inhuman","Kalahkan Mutantheart."},
        {"omori_perfectheart","Omori Route","Minor Imperfection","Kalahkan Perfectheart."},
        {"omori_boss_rush","Omori Route","Seriously, you're the coolest!","Selesaikan Boss Rush."},
        {"omori_repressed","Omori Route","Repressed","Kalahkan seluruh Something di dasar Lost Library."},
        {"omori_foes_filed","Omori Route","Foes Filed!","Lengkapi jurnal Foe Facts!."}
    };

    private static final List<Item> ITEMS;
    static {
        List<Item> items = new ArrayList<>();
        for (String[] row : DATA) items.add(new Item(row[0], row[1], row[2], row[3]));
        ITEMS = Collections.unmodifiableList(items);
    }
    private OmoriAchievementCatalog() {}
    public static List<Item> all() { return ITEMS; }
    public static int size() { return ITEMS.size(); }
    public static Item find(String id) {
        if (id == null) return null;
        for (Item item : ITEMS) if (item.id.equals(id)) return item;
        return null;
    }
}
