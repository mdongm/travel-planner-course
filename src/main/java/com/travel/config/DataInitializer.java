package com.travel.config;

import com.travel.dao.CityDao;
import com.travel.dao.SpotDao;
import com.travel.model.City;
import com.travel.model.FoodShop;
import com.travel.model.Spot;
import com.travel.service.AuthService;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;

/**
 * 首次启动时灌入演示数据：两个城市、景点、美食、住宿、交通、演示账号。
 *
 * <p>只在「城市表为空」时执行，所以重启不会重复插入，也不会覆盖你后来改的数据。</p>
 *
 * <p>数据全部是手工整理的公开信息（门票价格、坐标这种），属于演示数据，不保证实时准确。
 * application.yml 里 {@code app.demo-mode=true} 时，页面顶部会显示「演示数据」提示条。</p>
 */
@Component
public class DataInitializer implements ApplicationRunner {

    private final AuthService authService;
    private final CityDao cityDao;
    private final SpotDao spotDao;
    private final JdbcTemplate jdbc;

    public DataInitializer(AuthService authService, CityDao cityDao, SpotDao spotDao, JdbcTemplate jdbc) {
        this.authService = authService;
        this.cityDao = cityDao;
        this.spotDao = spotDao;
        this.jdbc = jdbc;
    }

    @Override
    public void run(ApplicationArguments args) {
        // 演示账号：admin/admin123、demo/demo123（已存在的库不会重复建）
        authService.initDemoAccounts();

        if (cityDao.countAll() > 0) {
            return;
        }

        Long chengdu = initChengdu();
        Long xian = initXian();
        initConfigs();
        System.out.println("[演示数据] 已初始化两座城市：成都(#" + chengdu + ")、西安(#" + xian + ")");
    }

    // ---------------- 成都 ----------------

    private Long initChengdu() {
        City c = city("成都", "四川", "天府之国，慢生活与美食之都，景点集中在市中心几公里内。",
                "人文历史,美食,自然风光", "春,秋", 30.6570, 104.0657, 1);
        Long cityId = cityDao.insert(c);

        spot(cityId, "宽窄巷子", "清代古街改造的街区，青砖灰瓦，适合拍照和喝茶。",
                "全天开放", "0", 120, 80, "人文历史,拍照,美食", "春,秋", "朋友", 30.6696, 104.0554);
        spot(cityId, "武侯祠", "三国文化主题祠堂，与锦里相邻，可一次逛完。",
                "08:00-18:00", "50", 90, 0, "人文历史,博物馆", "全年", "朋友", 30.6467, 104.0432);
        spot(cityId, "锦里古街", "紧挨武侯祠的仿古商业街，晚上灯笼亮起最好看。",
                "全天开放", "0", 120, 90, "美食,人文历史,夜景", "全年", "朋友", 30.6425, 104.0436);
        spot(cityId, "杜甫草堂", "杜甫流寓成都时的故居，园林清幽。",
                "08:00-18:30", "50", 90, 0, "人文历史,园林", "春,秋", "老人", 30.6609, 104.0289);
        spot(cityId, "成都大熊猫繁育研究基地", "看大熊猫的首选，建议早上去，熊猫更活跃。",
                "07:30-18:00", "55", 180, 0, "亲子,动物,自然风光", "全年", "亲子", 30.7333, 104.1467);
        spot(cityId, "春熙路", "市中心商圈，购物和吃饭都方便。",
                "全天开放", "0", 90, 120, "购物,美食", "全年", "朋友", 30.6577, 104.0811);
        spot(cityId, "人民公园", "老成都喝茶的地方，可以体验盖碗茶和掏耳朵。",
                "06:00-22:00", "0", 90, 40, "休闲,自然风光", "全年", "老人", 30.6603, 104.0577);
        spot(cityId, "金沙遗址博物馆", "商周时期古蜀王都遗址，太阳神鸟金饰就出土在这里。",
                "09:00-18:00", "70", 120, 0, "人文历史,博物馆", "全年", "亲子", 30.6812, 104.0126);
        spot(cityId, "文殊院", "市区里的千年古刹，香火旺，周边小吃也多。",
                "08:00-17:00", "0", 60, 30, "人文历史,美食", "全年", "老人", 30.6754, 104.0726);
        spot(cityId, "东郊记忆", "老厂房改造的文创园区，年轻人拍照的地方。",
                "全天开放", "0", 120, 60, "拍照,夜景,购物", "全年", "朋友", 30.6667, 104.1289);
        spot(cityId, "浣花溪公园", "杜甫草堂旁边的免费公园，本地人散步的地方。",
                "06:00-22:00", "0", 60, 0, "自然风光,园林", "春,秋", "老人", 30.6600, 104.0300);
        spot(cityId, "天府广场", "成都的地理中心，往北是科技馆，往南是春熙路。",
                "全天开放", "0", 45, 0, "购物,夜景", "全年", "朋友", 30.6574, 104.0657);

        food(cityId, "龙抄手（春熙路店）", "红油抄手、钟水饺", 45, "春熙路南段", "10:00-21:00", 30.6570, 104.0800);
        food(cityId, "陈麻婆豆腐", "麻婆豆腐、回锅肉", 70, "西玉龙街", "11:00-21:00", 30.6680, 104.0680);
        food(cityId, "小谭豆花", "豆花、甜水面", 25, "锦里附近", "08:00-20:00", 30.6430, 104.0440);
        food(cityId, "蜀九香火锅", "牛油火锅", 120, "武侯祠大街", "11:00-23:00", 30.6450, 104.0420);
        food(cityId, "钟水饺（人民公园店）", "红油水饺、担担面", 35, "人民公园东门", "09:00-20:00", 30.6605, 104.0580);
        food(cityId, "马旺子川菜馆", "毛血旺、甜皮鸭", 80, "人民公园附近", "10:00-21:00", 30.6590, 104.0565);
        food(cityId, "甘食记肥肠粉", "肥肠粉、锅盔", 30, "文殊院", "07:00-20:00", 30.6750, 104.0720);

        hotel(cityId, "春熙路商圈", "中高", 450, "市中心，地铁方便，适合第一次来", 30.6577, 104.0811);
        hotel(cityId, "武侯祠片区", "中", 280, "离景点近，晚上可以逛锦里", 30.6440, 104.0430);
        hotel(cityId, "人民公园周边", "经济", 180, "老城区，性价比高", 30.6603, 104.0577);

        transport(cityId, "地铁", "成都地铁", "2-8 元按里程", 35);
        transport(cityId, "公交", "市区公交", "2 元", 20);
        transport(cityId, "出租车", "出租车 / 网约车", "起步价 8 元", 25);
        return cityId;
    }

    // ---------------- 西安 ----------------

    private Long initXian() {
        City c = city("西安", "陕西", "十三朝古都，城墙内外都是历史，面食和夜市很出名。",
                "人文历史,美食,博物馆", "春,秋", 34.2610, 108.9530, 2);
        Long cityId = cityDao.insert(c);

        spot(cityId, "秦始皇兵马俑", "世界文化遗产，建议请讲解或租语音导览。",
                "08:30-17:30", "120", 180, 0, "人文历史,博物馆", "全年", "朋友", 34.3853, 109.2734);
        spot(cityId, "大雁塔", "唐代佛塔，北广场有音乐喷泉。",
                "08:00-18:00", "50", 90, 0, "人文历史,夜景", "全年", "朋友", 34.2186, 108.9640);
        spot(cityId, "西安城墙", "可以租自行车绕城一圈，约 1.5 小时。",
                "08:00-22:00", "54", 120, 0, "人文历史,夜景,骑行", "全年", "朋友", 34.2610, 108.9530);
        spot(cityId, "回民街", "小吃一条街，晚上人多。",
                "全天开放", "0", 120, 100, "美食,夜景", "全年", "朋友", 34.2658, 108.9475);
        spot(cityId, "陕西历史博物馆", "国宝级文物很多，需提前预约。",
                "09:00-17:30", "0", 150, 0, "博物馆,人文历史", "全年", "老人", 34.2240, 108.9530);
        spot(cityId, "钟楼", "市中心地标，夜景好看。",
                "08:30-21:00", "30", 60, 0, "人文历史,夜景", "全年", "朋友", 34.2619, 108.9450);
        spot(cityId, "大唐不夜城", "大雁塔南边的步行街，晚上灯光和街头表演都值得看。",
                "全天开放", "0", 120, 80, "夜景,美食,拍照", "全年", "朋友", 34.2180, 108.9640);
        spot(cityId, "碑林博物馆", "书法碑刻收藏最多的地方，喜欢历史的可以逛很久。",
                "08:00-18:15", "75", 90, 0, "人文历史,博物馆", "全年", "老人", 34.2540, 108.9550);
        spot(cityId, "永兴坊", "陕西非遗美食街，摔碗酒就在这里。",
                "10:00-22:00", "0", 90, 70, "美食", "全年", "朋友", 34.2680, 108.9600);
        spot(cityId, "小雁塔", "比大雁塔安静，院子里的荐福寺很适合慢逛。",
                "09:00-17:00", "0", 60, 0, "人文历史,园林", "全年", "老人", 34.2450, 108.9450);
        spot(cityId, "大明宫国家遗址公园", "唐代皇宫遗址，地方很大，建议留足时间。",
                "08:30-18:00", "60", 150, 0, "人文历史,自然风光", "春,秋", "朋友", 34.2960, 108.9600);

        food(cityId, "老孙家泡馍", "牛羊肉泡馍", 55, "回民街", "10:00-21:00", 34.2658, 108.9475);
        food(cityId, "老米家大雨泡馍", "泡馍、小炒", 50, "回民街", "10:00-22:00", 34.2660, 108.9480);
        food(cityId, "biangbiang 面馆", "油泼面、biangbiang 面", 30, "钟楼附近", "10:00-21:00", 34.2620, 108.9455);
        food(cityId, "子午路张记肉夹馍", "肉夹馍、凉皮", 20, "大雁塔附近", "09:00-21:00", 34.2190, 108.9635);
        food(cityId, "西安饭庄", "葫芦鸡、陕菜", 100, "钟楼东", "11:00-21:00", 34.2615, 108.9460);
        food(cityId, "樊记腊汁肉夹馍", "腊汁肉夹馍、冰峰", 25, "竹笆市", "09:00-20:00", 34.2620, 108.9440);
        food(cityId, "西安老碗面", "油泼面、葫芦头", 35, "南门里", "10:00-21:00", 34.2530, 108.9460);

        hotel(cityId, "钟楼商圈", "中高", 400, "市中心，去各个景点都方便", 34.2619, 108.9450);
        hotel(cityId, "大雁塔片区", "中", 320, "晚上可以看喷泉", 34.2200, 108.9640);
        hotel(cityId, "火车站周边", "经济", 200, "交通枢纽，性价比高", 34.2750, 108.9540);

        transport(cityId, "地铁", "西安地铁", "2-8 元按里程", 35);
        transport(cityId, "公交", "市区公交", "1-2 元", 18);
        transport(cityId, "出租车", "出租车 / 网约车", "起步价 9 元", 25);
        return cityId;
    }

    // ---------------- 配置 ----------------

    private void initConfigs() {
        // 没有真实密钥时，配置值明确写成 DEMO_NOT_CONFIGURED，避免把模拟说成真实调用
        config("map.api-key", "DEMO_NOT_CONFIGURED", "地图开放平台密钥（演示环境未配置）");
        config("weather.api-key", "DEMO_NOT_CONFIGURED", "天气接口密钥（演示环境未配置）");
        config("site.name", "旅行方案智能规划平台", "网站名称");
        config("packing.extra-items", "", "打包清单里额外附加的条目，英文逗号分隔（例如：行程单打印件,充电宝）");
        config("tips.notice", "", "出行贴士页顶部公告（留空则不显示）");
    }

    private void config(String key, String value, String remark) {
        jdbc.update("insert into t_api_config(config_key,config_value,remark,updated_at) values(?,?,?,CURRENT_TIMESTAMP)",
                key, value, remark);
    }

    // ---------------- 构造小工具 ----------------

    private City city(String name, String province, String intro, String tags, String season,
                      double lat, double lng, int sort) {
        City c = new City();
        c.setName(name);
        c.setProvince(province);
        c.setIntro(intro);
        c.setCoverImg(null);
        c.setTags(tags);
        c.setSeason(season);
        c.setLat(lat);
        c.setLng(lng);
        c.setSortNo(sort);
        c.setStatus(1);
        return c;
    }

    private void spot(Long cityId, String name, String intro, String openTime, String ticket,
                      int minutes, int perCapita, String tags, String season, String crowd,
                      double lat, double lng) {
        Spot s = new Spot();
        s.setCityId(cityId);
        s.setName(name);
        s.setIntro(intro);
        s.setOpenTime(openTime);
        s.setTicketPrice(new BigDecimal(ticket));
        s.setSuggestMinutes(minutes);
        s.setPerCapita(new BigDecimal(perCapita));
        s.setTags(tags);
        s.setSeason(season);
        s.setCrowd(crowd);
        s.setLat(lat);
        s.setLng(lng);
        s.setSortNo(0);
        s.setStatus(1);
        spotDao.insert(s);
    }

    private void food(Long cityId, String name, String dish, int perCapita, String address,
                      String openTime, double lat, double lng) {
        FoodShop f = new FoodShop();
        f.setCityId(cityId);
        f.setName(name);
        f.setDish(dish);
        f.setPerCapita(new BigDecimal(perCapita));
        f.setAddress(address);
        f.setOpenTime(openTime);
        f.setTags(dish);
        f.setLat(lat);
        f.setLng(lng);
        f.setStatus(1);
        spotDao.insertFood(f);
    }

    private void hotel(Long cityId, String name, String priceLevel, int avgPrice, String intro,
                       double lat, double lng) {
        jdbc.update("insert into t_hotel_zone(city_id,name,price_level,avg_price,intro,lat,lng,status) "
                + "values(?,?,?,?,?,?,?,1)", cityId, name, priceLevel, new BigDecimal(avgPrice), intro, lat, lng);
    }

    private void transport(Long cityId, String type, String name, String priceDesc, int avgSpeed) {
        jdbc.update("insert into t_transport(city_id,type,name,price_desc,avg_speed,status) values(?,?,?,?,?,1)",
                cityId, type, name, priceDesc, avgSpeed);
    }
}
