package commodityMarket.myagent3;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.io.Serializable;
import java.net.InetAddress;
import java.net.UnknownHostException;

import commodityMarket.domain.CommodityAssets;
import commodityMarket.domain.CommodityMarket;
import commodityMarket.domain.CommodityUtilityProfile;
import ddejonge.negoServer.Logger;

public class RunMarketAndFiveAgents {
	
	/**
	 * Starts 5 negotiators, each in a new thread.
	 *
	 * EJERCICIO 3: copia del lanzador del ejercicio 2 en la que cada agente puede usar unos grados de
	 * concesión distintos.
	 *
	 * Argumentos opcionales:
	 * <ol>
	 *   <li>{@code instanceFile}: fichero con una instancia del mercado (activos + requisitos).
	 *       Si existe se carga; si no, se genera una instancia aleatoria y se guarda en él.</li>
	 *   <li>{@code durationSeconds}: duración de la negociación (por defecto 30 s).</li>
	 * </ol>
	 * Propiedades de sistema:
	 * <ul>
	 *   <li>{@code -Dnb3.concessions="a1,a2;a1,a2;a1,a2;a1,a2;a1,a2"}: grados de concesión de Alice, Bob,
	 *       Charles, David y Eve, en ese orden. Por defecto todos usan los de la librería (2, 4).</li>
	 *   <li>{@code -Dnb3.agentLogs=false}: no escribe los logs de búsqueda/negociación de los agentes.</li>
	 * </ul>
	 *
	 * @param args
	 */
	public static void main(String[] args) {
		
		String[] names = {"Alice", "Bob", "Charles", "David", "Eve"};
		
		//If this method is called on 23 December 2015 at exactly 15:50 
		// then the dateString will be:  2015_12_23__15-30-00
		String dateString = Logger.getDateString();
		
		//Set the path where all the log files will be stored.
		String logfolderPath = "log/" + dateString;
		
		// El servidor crea su carpeta de logs con File.mkdir() (no recursivo): si "log/" no existe,
		// server.log no se puede escribir. Se crea aquí la ruta completa.
		new File(logfolderPath).mkdirs();
		
		//Set the duration of the negotiations to 30 seconds.
		int negotiationLength = 30*1000;
		if(args.length >= 2){
			negotiationLength = Integer.parseInt(args[1]) * 1000;
		}
		
		boolean agentLogs = !"false".equalsIgnoreCase(System.getProperty("nb3.agentLogs", "true"));
		double[][] concessions = parseConcessions(System.getProperty("nb3.concessions"), names.length);
		
		
		//Run an instance of the Commodity Market
		CommodityMarket market = new CommodityMarket(logfolderPath, negotiationLength);
		
		CommodityAssets assets;
		CommodityUtilityProfile utilityProfile;
		
		if(args.length >= 1){
			Serializable[] instance = loadOrCreateInstance(new File(args[0]));
			assets = (CommodityAssets) instance[0];
			utilityProfile = (CommodityUtilityProfile) instance[1];
		}else{
			assets = CommodityAssets.getRandomInstance();
			utilityProfile = CommodityUtilityProfile.getRandomProfile(assets.NUM_AGENTS, assets.NUM_COMMODITIES);
		}
		
		market.setAssets(assets);
		market.setUtilityProfile(utilityProfile);
		
		System.out.println("RunMarketAndFiveAgents.main() duration=" + (negotiationLength / 1000) + "s agentLogs=" + agentLogs
				+ (args.length >= 1 ? " instance=" + args[0] : ""));
		
		market.start();
		
		
		try {
			
			InetAddress serverAddress = InetAddress.getLocalHost();
			
			for(int i=0; i<5; i++){
				
				double a1 = concessions[i][0];
				double a2 = concessions[i][1];
				System.out.println("RunFiveAgents.main() starting agent " + names[i] + " a1=" + a1 + " a2=" + a2);
				
				MyNegotiator agent = new MyNegotiator(names[i], serverAddress, 1234, a1, a2);
				if(agentLogs){
					agent.enableLoggers(logfolderPath);
				}
				agent.start();
			}
			
		}catch (UnknownHostException e) {
			e.printStackTrace();
		}
		
	}
	
	/**
	 * Interpreta "a1,a2;a1,a2;..." (un par por agente). Si es null, todos usan los valores por defecto.
	 */
	static double[][] parseConcessions(String spec, int numAgents){
		
		double[][] result = new double[numAgents][2];
		for(int i=0; i<numAgents; i++){
			result[i][0] = MyNegotiator.DEFAULT_A1;
			result[i][1] = MyNegotiator.DEFAULT_A2;
		}
		if(spec == null || spec.trim().isEmpty()){
			return result;
		}
		
		String[] pairs = spec.split(";");
		if(pairs.length != numAgents){
			throw new IllegalArgumentException("nb3.concessions debe tener " + numAgents + " pares a1,a2 separados por ';': " + spec);
		}
		for(int i=0; i<numAgents; i++){
			String[] values = pairs[i].split(",");
			result[i][0] = Double.parseDouble(values[0].trim());
			result[i][1] = Double.parseDouble(values[1].trim());
		}
		return result;
	}
	
	/**
	 * Carga una instancia (activos + perfil de utilidad) de un fichero, o la genera aleatoriamente
	 * y la guarda si el fichero no existe.
	 */
	static Serializable[] loadOrCreateInstance(File file){
		
		try{
			if(file.exists()){
				try(ObjectInputStream in = new ObjectInputStream(new FileInputStream(file))){
					return (Serializable[]) in.readObject();
				}
			}
			
			CommodityAssets assets = CommodityAssets.getRandomInstance();
			CommodityUtilityProfile profile = CommodityUtilityProfile.getRandomProfile(assets.NUM_AGENTS, assets.NUM_COMMODITIES);
			Serializable[] instance = new Serializable[]{assets, profile};
			
			if(file.getParentFile() != null){
				file.getParentFile().mkdirs();
			}
			try(ObjectOutputStream out = new ObjectOutputStream(new FileOutputStream(file))){
				out.writeObject(instance);
			}
			return instance;
			
		}catch(IOException | ClassNotFoundException e){
			throw new RuntimeException("RunMarketAndFiveAgents.loadOrCreateInstance() Error with file " + file, e);
		}
	}

}
