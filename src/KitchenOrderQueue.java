import javax.xml.crypto.Data;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;

public class KitchenOrderQueue {
    private final List<Order> orders;
    private int preparedOrdersCount;
    private int minCommonIngredients;
    private int maxPreparationDifference;
    private int preferredBatchSize;
    private int maxDishesPerBatch;
    private List<String> replaceableOrderTypes;
    private List<String> orderTypes;

    public KitchenOrderQueue(int minCommonIngredients,List<String> orderTypes,List<String> replaceableOrderTypes,int maxDishesPerBatch,
                             int maxPreparationDifference,int preferredBatchSize){
        this.orders = new ArrayList<>();
        this.preparedOrdersCount = 0;
        this.minCommonIngredients = minCommonIngredients;
        this.maxPreparationDifference = maxPreparationDifference;
        this.preferredBatchSize = preferredBatchSize;
        this.maxDishesPerBatch = maxDishesPerBatch;
        this.replaceableOrderTypes= replaceableOrderTypes;
        this.orderTypes = orderTypes;

        createBatchThread();
    }

    //נבדוק האם זה באמת הזמנה חדשה או שהיא כבר קיימת ברשימת הזמנות
    //במידה וזה הזמנה חדשה נוסיף אותה, במידה וזה הזמנה קיימת
    //נרצה לשנות את ההזמנה הקיימת

    public boolean add(Order order){
        //אם הזמנה אחת מכילה יותר מ־ maxDishesPerBatch  מנות, אין להוסיף אותה כלל למערכת.
        if (order.getDishes().size()>this.maxDishesPerBatch){
            return false;
        }
        //בדיקה - נבדוק האם הסוג ההזמנה קיים לנו ברשימה של סוגי ההזמנות
        if (!this.orderTypes.contains(order.getType())){
           return false;
        }
       //אימפרטיבי
        if (isOldOrder(order.getId())){ //אם חוזר תשובה חיובית ההזמנה ישנה
            if (this.replaceableOrderTypes.contains(order.getType())){//אם חוזר תשובה חיובית אפשר לחהליף להם את המנות
                int index = findOrderByOrderId(order.getId());
                    this.orders.set(index,order);
            }else { //אם הסוג שלה לא קיים
                return false;
            }
        }else {
            this.orders.add(order);
        }
        return true;
    }

    //דקלרטיבי
    private boolean isOldOrderD(int orderId){
       return this.orders.stream().anyMatch(order -> order.getId()==orderId);
    }



    //פונקציית עזר אימפרטיבית שמחזריה תשובה האם זה השמנה חדשה או ישנה
    private boolean isOldOrder(int orderId){
        for (int i = 0; i < this.orders.size(); i++) {
            if (this.orders.get(i).getId()==orderId){
                return true;
            }
        }
        return false;
    }
    //מציאה של המיקום
    private int findOrderByOrderId(int orderId){
        for (int i = this.orders.size()-1; i >=0 ; i--) {
            if (this.orders.get(i).getId()==orderId){
               return i;
            }
        }
        return -1;
    }

//    טרייד ראשון :
//    ירוץ על רשימת ההזמנות כל 10 שניות ,
//    יבדוק האם קיימת קבוצה שעומדת ב3 התנאים ובמידה וכן יש להסיר אותה מהרשימה ולשלוח
//    KitchenUtils.prepareOrders(...)
//    ולהדפיס את הרשימה ואת זמן תחילת ההכנה
//    count*


    private void createBatchThread() {
        new Thread(()->{
         while (true){
             synchronized (this.orders){
                 prepareBatches();
             }
             try {
                 Thread.sleep(10000);
             } catch (InterruptedException e) {
                 throw new RuntimeException(e);
             }
         }
         
        }).start();
    }

    //

    private void prepareBatches() {
        if (this.orders.size() < this.preferredBatchSize){
            return;
        }
        List<Order> batch = new ArrayList<>();
        int dishCount = 0;
//        קבוצה תיחשב תקינה רק אם כל ההזמנות שבה עומדות בכל התנאים הבאים:
//•	הפרש זמן ההכנה בין כל שתי הזמנות אינו עולה על maxPreparationDifference
//•	לכל זוג הזמנות קיימים לפחות  3 מרכיבים משותפים.
//•	מספר המנות הכולל במחזור אינו עולה על maxDishesPerBatch

        for (int i = 0; i < this.orders.size()-1; i++) {
            //האם ההפרש ביני לבין זאת שאחרי קטן מהמקסימום המותר
           if (Math.abs(this.orders.get(i).getPreparationTime() -
                   this.orders.get(i+1).getPreparationTime())<= this.maxPreparationDifference){
               //האם הכמות מנות הכוללת שקיימת בקבוצה (הרשימה החדשה) לא עוברת את המקסימום מנות
                if (hasEnoughIngredients(this.orders.get(i),this.orders.get(i+1))){
                    if (dishCount + this.orders.get(i).getDishes().size() <= this.maxDishesPerBatch){
                        if (i==this.orders.size()-2){
                            if (dishCount + this.orders.get(i+1).getDishes().size() <= this.maxDishesPerBatch) {
                                batch.add(this.orders.get(i + 1));
                                dishCount+=this.orders.get(i+1).getDishes().size();
                            }
                        }
                        batch.add(this.orders.get(i));
                        dishCount+=this.orders.get(i).getDishes().size();
                    }
                }
           }

        }
        if (batch.size()>= this.preferredBatchSize){
            KitchenUtils.prepareOrders(batch);
            this.orders.removeAll(batch);
            System.out.println("The orders :" + batch);
            System.out.println("Time..." + new Date());
        }
    }
    //האם יש לי ולזאת שאחרי לפחות ...מרכיבים זהים
    private boolean hasEnoughIngredients(Order order1, Order order2) {
        long count =  order1.getIngredients().stream()
                .filter(order2.getIngredients()::contains)
                .count();
        if (count>=this.minCommonIngredients){
            return true;
        }
        return false;
    }


}
