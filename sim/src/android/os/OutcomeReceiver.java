package android.os;public interface OutcomeReceiver<R,E extends Throwable>{default void onError(E e){}void onResult(R r);}
